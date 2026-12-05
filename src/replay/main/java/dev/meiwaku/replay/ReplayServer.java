package dev.meiwaku.replay;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.api.ReplayApi;
import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.core.replay.RecordingIO;
import dev.meiwaku.core.replay.RecordingStore;
import dev.meiwaku.core.voice.VoiceHub;
import dev.meiwaku.replay.net.ReplayChunkPayload;
import dev.meiwaku.replay.net.ReplayEndPayload;
import dev.meiwaku.replay.net.ReplayExitPayload;
import dev.meiwaku.replay.net.ReplayStartPayload;
import dev.meiwaku.replay.net.ReplaySyncPayload;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/**
 * 視聴のサーバー側（ReplayApi の実装）。
 * 視聴者をスペクテイターにして録画のカメラ位置へ飛ばし、クリップをクライアントへ送り、声を再生時刻に合わせて流す。
 * 終了・ESC・切断・死亡・サーバー停止・ウォッチドッグのどれでも {@link #end} → {@link #restore} で必ず元へ戻す。
 */
public final class ReplayServer implements ReplayApi {
	/** クライアントから何も届かない時間（tick）。超えたら強制終了して元へ戻す。 */
	private static final int WATCHDOG_TICKS = 20 * 60;
	/** 追従テレポートの間隔（tick）。チャンクを読み込ませるため 1 秒ごと。 */
	private static final int FOLLOW_INTERVAL = 20;
	/** 1 server tick に送るチャンク数。 */
	private static final int CHUNKS_PER_TICK = 8;
	private static final int MAX_SPEAKERS = 6;

	/** サーバー側の再生位置の推定。クライアントの報告 + 経過時間。 */
	record Est(int clip, int tick, int state, int speed, long nanos) {
		double tickNow() {
			if (state != ReplaySyncPayload.PLAYING) return tick;
			return tick + (System.nanoTime() - nanos) / 50_000_000.0 * speed;
		}
	}

	static final class Session {
		final UUID id;
		final MinecraftServer server;
		volatile ServerPlayer player;
		final ViewerState saved;
		final List<Recording> clips;
		final PlaybackTimeline.VoiceSlot[][] slots;
		final Map<UUID, VoiceHub.Playback> playbacks = new ConcurrentHashMap<>();
		final ArrayDeque<ReplayChunkPayload> queue = new ArrayDeque<>();
		volatile Est est;
		volatile boolean closed;
		int lastMsgTick;
		int lastFollowTick;
		int followClip = -1;
		// 声スレッドだけが触る
		int voiceClip = -1;
		int voiceIdx;

		Session(ServerPlayer p, ViewerState saved, List<Recording> clips) {
			this.id = p.getUUID();
			this.server = p.level().getServer();
			this.player = p;
			this.saved = saved;
			this.clips = clips;
			this.slots = new PlaybackTimeline.VoiceSlot[clips.size()][];
			for (int i = 0; i < slots.length; i++) slots[i] = PlaybackTimeline.voiceSlots(clips.get(i).voice);
		}
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
	/** 読込中（まだ視聴モードに入っていない）の視聴者。二重起動を防ぐ。 */
	private static final Set<UUID> LOADING = ConcurrentHashMap.newKeySet();
	private static ScheduledExecutorService voiceThread;

	// ================= 登録 =================

	static void init() {
		ServerPlayNetworking.registerGlobalReceiver(ReplaySyncPayload.TYPE, (payload, ctx) -> onSync(ctx.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(ReplayExitPayload.TYPE, (payload, ctx) -> {
			Session s = SESSIONS.get(ctx.player().getUUID());
			if (s != null) end(s, false, true);
		});

		ServerTickEvents.END_SERVER_TICK.register(ReplayServer::tick);

		// 切断: ログアウト処理の前に元へ戻す。pending ファイルは残し、次回ログインで念のためもう一度復元する。
		ServerPlayerEvents.LEAVE.register(player -> {
			Session s = SESSIONS.get(player.getUUID());
			if (s != null) end(s, false, false);
			LOADING.remove(player.getUUID());
		});
		// ログイン: 前回の視聴が切断などで中断されていたら復元する。
		ServerPlayerEvents.JOIN.register(player -> {
			MinecraftServer server = player.level().getServer();
			Optional<ViewerState> pending = ViewerState.load(server, player.getUUID());
			if (pending.isEmpty()) return;
			if (SESSIONS.containsKey(player.getUUID())) return;
			restore(server, player, pending.get());
			ViewerState.delete(server, player.getUUID());
			player.sendSystemMessage(Component.literal("視聴が中断されていたので、元の場所に戻しました"), true);
		});
		// 死亡: 視聴中ならスペクテイターのまま死なせず、元の状態に戻して死亡を取り消す。
		ServerPlayerEvents.ALLOW_DEATH.register((player, source, amount) -> {
			Session s = SESSIONS.get(player.getUUID());
			if (s == null) return true;
			float hp = s.saved.health();
			end(s, true, true);
			player.setHealth(Math.max(1f, hp));
			return false;
		});
		// サーバー停止: プレイヤー保存より前に全員戻す。
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Session s : new ArrayList<>(SESSIONS.values())) end(s, false, true);
			LOADING.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SESSIONS.clear());

		voiceThread = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "meiwaku-replay-voice");
			t.setDaemon(true);
			return t;
		});
		voiceThread.scheduleAtFixedRate(() -> {
			try { voiceStep(); } catch (Throwable t) { Meiwaku.LOG.error("replay voice", t); }
		}, 20, 20, TimeUnit.MILLISECONDS);
	}

	// ================= ReplayApi =================

	@Override
	public void watch(ServerPlayer player, WatchRequest req) {
		MinecraftServer server = player.level().getServer();
		if (server == null || req == null || req.clips() == null || req.clips().isEmpty()) return;
		if (!ServerPlayNetworking.canSend(player, ReplayStartPayload.TYPE)) {
			player.sendSystemMessage(Component.literal("この動画を見るには、クライアントにも迷惑系YouTuber Modが必要です"), true);
			return;
		}
		UUID pid = player.getUUID();
		if (!LOADING.add(pid)) return;
		Session old = SESSIONS.get(pid);
		if (old != null) end(old, false, true);

		List<CompletableFuture<Optional<Recording>>> futures = new ArrayList<>();
		for (UUID clipId : req.clips()) futures.add(RecordingStore.load(server, clipId));
		CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).whenComplete((v, err) -> server.execute(() -> {
			LOADING.remove(pid);
			ServerPlayer p = server.getPlayerList().getPlayer(pid);
			if (p == null || p.hasDisconnected()) return;
			List<Recording> clips = new ArrayList<>();
			for (CompletableFuture<Optional<Recording>> f : futures) {
				Optional<Recording> r = f.getNow(Optional.empty());
				r.ifPresent(clips::add);
			}
			if (err != null || clips.isEmpty()) {
				p.sendSystemMessage(Component.literal("録画データが見つかりませんでした"), true);
				return;
			}
			begin(p, req, clips);
		}));
	}

	@Override
	public void stop(ServerPlayer player) {
		LOADING.remove(player.getUUID());
		Session s = SESSIONS.get(player.getUUID());
		if (s != null) end(s, true, true);
	}

	// ================= 開始・終了 =================

	private static void begin(ServerPlayer p, WatchRequest req, List<Recording> clips) {
		MinecraftServer server = p.level().getServer();
		Session prev = SESSIONS.get(p.getUUID());
		if (prev != null) end(prev, false, true);

		// 先に送るデータを作る（失敗したら何も変えない）
		List<byte[]> blobs = new ArrayList<>();
		try {
			for (Recording r : clips) blobs.add(encodeWithoutVoice(r));
		} catch (IOException e) {
			Meiwaku.LOG.error("録画の送信用データ作成に失敗", e);
			p.sendSystemMessage(Component.literal("録画データを読み込めませんでした"), true);
			return;
		}

		ViewerState saved = ViewerState.capture(p);
		saved.save(server, p.getUUID()); // 状態を変える前に必ず保存する
		Session s = new Session(p, saved, clips);
		s.lastMsgTick = server.getTickCount();
		s.lastFollowTick = server.getTickCount();
		SESSIONS.put(p.getUUID(), s);

		try {
			p.setGameMode(GameType.SPECTATOR);
			followTeleport(s, p, 0, 0);

			List<Integer> sizes = new ArrayList<>();
			for (byte[] b : blobs) sizes.add(b.length);
			List<Integer> ct = new ArrayList<>();
			List<String> tx = new ArrayList<>();
			List<Integer> cc = new ArrayList<>();
			if (req.comments() != null) {
				for (TimedComment c : req.comments()) {
					ct.add(c.tick());
					tx.add(c.text() == null ? "" : (c.text().length() > 100 ? c.text().substring(0, 100) : c.text()));
					cc.add(c.color());
				}
			}
			String title = req.title() == null ? "" : (req.title().length() > 100 ? req.title().substring(0, 100) : req.title());
			ServerPlayNetworking.send(p, new ReplayStartPayload(title, req.views(), sizes, ct, tx, cc));
			for (int i = 0; i < blobs.size(); i++) {
				byte[] b = blobs.get(i);
				for (int off = 0; off < b.length; off += ReplayChunkPayload.MAX_DATA) {
					int n = Math.min(ReplayChunkPayload.MAX_DATA, b.length - off);
					byte[] part = new byte[n];
					System.arraycopy(b, off, part, 0, n);
					s.queue.add(new ReplayChunkPayload(i, off, part));
				}
			}
			openVoice(s, p);
		} catch (RuntimeException e) {
			Meiwaku.LOG.error("視聴の開始に失敗。元へ戻します", e);
			end(s, false, true);
		}
	}

	private static byte[] encodeWithoutVoice(Recording r) throws IOException {
		Recording c = new Recording();
		c.id = r.id; c.owner = r.owner; c.ownerName = r.ownerName; c.dimension = r.dimension;
		c.createdEpochMs = r.createdEpochMs; c.durationTicks = r.durationTicks;
		c.selfieTicks = r.selfieTicks; c.talkTicks = r.talkTicks;
		c.tags.addAll(r.tags); c.camera.addAll(r.camera); c.frames.addAll(r.frames);
		c.sounds.addAll(r.sounds); c.blocks.addAll(r.blocks); c.chat.addAll(r.chat);
		ByteArrayOutputStream bos = new ByteArrayOutputStream();
		RecordingIO.write(c, bos);
		return bos.toByteArray();
	}

	/** 話者ごとに視聴者だけに聞こえるチャンネルを開く（SVC が無ければ何もしない）。 */
	private static void openVoice(Session s, ServerPlayer p) {
		if (!VoiceHub.available()) return;
		Set<UUID> speakers = new LinkedHashSet<>();
		for (Recording r : s.clips) for (Recording.VoiceChunk v : r.voice) {
			speakers.add(v.speaker());
			if (speakers.size() >= MAX_SPEAKERS) break;
		}
		for (UUID sp : speakers) {
			VoiceHub.Playback pb = VoiceHub.openPlayback(p);
			if (pb != null) s.playbacks.put(sp, pb);
		}
	}

	/**
	 * 視聴を終えて元の状態へ戻す（何度呼んでも安全）。
	 * @param notifyClient クライアントへ終了を知らせる（クライアント発の終了・切断では false）
	 * @param deleteSaved  pending ファイルを消す（切断時は次回ログインの再確認のため残す）
	 */
	static void end(Session s, boolean notifyClient, boolean deleteSaved) {
		if (s.closed) return;
		s.closed = true;
		SESSIONS.remove(s.id, s);
		for (VoiceHub.Playback pb : s.playbacks.values()) {
			try { pb.close(); } catch (RuntimeException e) { Meiwaku.LOG.warn("voice close", e); }
		}
		s.playbacks.clear();
		ServerPlayer p = s.player;
		if (p != null) {
			try {
				restore(s.server, p, s.saved);
			} catch (RuntimeException e) {
				Meiwaku.LOG.error("視聴者の復元に失敗 {}", s.id, e);
				deleteSaved = false; // 次回ログイン時にもう一度試す
			}
			if (notifyClient && !p.hasDisconnected() && ServerPlayNetworking.canSend(p, ReplayEndPayload.TYPE)) {
				ServerPlayNetworking.send(p, new ReplayEndPayload());
			}
		}
		if (deleteSaved) ViewerState.delete(s.server, s.id);
	}

	/** 元のディメンション・位置・向き・ゲームモードへ戻す。 */
	static void restore(MinecraftServer server, ServerPlayer p, ViewerState vs) {
		GameType gt = GameType.byName(vs.gameType(), GameType.SURVIVAL);
		p.setGameMode(gt);
		ServerLevel lv = levelFor(server, vs.dimension(), p.level());
		if (p.isPassenger()) p.stopRiding();
		p.teleportTo(lv, vs.x(), vs.y(), vs.z(), Set.of(), vs.yaw(), vs.pitch(), true);
		p.resetFallDistance();
	}

	private static ServerLevel levelFor(MinecraftServer server, String dimension, ServerLevel fallback) {
		Identifier id = Identifier.tryParse(dimension == null ? "" : dimension);
		if (id == null) return fallback;
		ServerLevel lv = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		return lv != null ? lv : fallback;
	}

	// ================= 毎 tick =================

	private static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) return;
		int now = server.getTickCount();
		for (Session s : new ArrayList<>(SESSIONS.values())) {
			if (s.closed) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(s.id);
			if (p == null) { // 切断済み（LEAVE を取り逃した場合の保険。pending は残す）
				end(s, false, false);
				continue;
			}
			if (p != s.player) { // リスポーン等でオブジェクトが替わった
				s.player = p;
				p.setGameMode(GameType.SPECTATOR);
			}
			if (now - s.lastMsgTick > WATCHDOG_TICKS) {
				Meiwaku.LOG.warn("視聴者 {} から応答が無いので視聴を打ち切る", p.getName().getString());
				end(s, true, true);
				continue;
			}
			// クリップ送信（少しずつ）
			for (int i = 0; i < CHUNKS_PER_TICK && !s.queue.isEmpty(); i++) ServerPlayNetworking.send(p, s.queue.poll());
			// 追従テレポート: 1 秒ごと、またはクリップが替わった時
			Est e = s.est;
			int clip = e == null ? 0 : e.clip();
			if (now - s.lastFollowTick >= FOLLOW_INTERVAL || clip != s.followClip) {
				s.lastFollowTick = now;
				double t = e == null ? 0 : e.tickNow();
				try { followTeleport(s, p, clip, t); }
				catch (RuntimeException ex) { Meiwaku.LOG.error("追従テレポートに失敗", ex); }
			}
		}
	}

	/** クリップ clip の時刻 t のカメラ位置へ視聴者を飛ばす（録画のディメンションへも）。カメラが無ければ飛ばさない。 */
	private static void followTeleport(Session s, ServerPlayer p, int clip, double t) {
		if (clip < 0 || clip >= s.clips.size()) return;
		s.followClip = clip;
		Recording r = s.clips.get(clip);
		PlaybackTimeline.CameraPose cp = PlaybackTimeline.cameraAt(r, t);
		if (cp == null) return;
		ServerLevel lv = levelFor(s.server, r.dimension, p.level());
		if (p.isPassenger()) p.stopRiding();
		p.teleportTo(lv, cp.x(), cp.y(), cp.z(), Set.of(), cp.yaw(), cp.pitch(), true);
	}

	private static void onSync(ServerPlayer player, ReplaySyncPayload pl) {
		Session s = SESSIONS.get(player.getUUID());
		if (s == null) return;
		int clip = Math.max(0, Math.min(pl.clip(), s.clips.size() - 1));
		s.lastMsgTick = s.server.getTickCount();
		s.est = new Est(clip, Math.max(0, pl.tick()), pl.state(), pl.speed() >= 2 ? 2 : 1, System.nanoTime());
	}

	// ================= 声（専用スレッド・20ms ごと） =================

	private static void voiceStep() {
		if (SESSIONS.isEmpty()) return;
		for (Session s : SESSIONS.values()) {
			if (s.closed || s.playbacks.isEmpty()) continue;
			Est e = s.est;
			if (e == null || e.state() != ReplaySyncPayload.PLAYING || e.speed() != 1) continue; // 一時停止・倍速・読込中は無音
			int clip = e.clip();
			if (clip < 0 || clip >= s.clips.size()) continue;
			long estMs = (long) (e.tickNow() * 50.0);
			PlaybackTimeline.VoiceSlot[] slots = s.slots[clip];
			if (s.voiceClip != clip) {
				s.voiceClip = clip;
				s.voiceIdx = PlaybackTimeline.voiceLowerBound(slots, estMs - 60);
			}
			List<Recording.VoiceChunk> voice = s.clips.get(clip).voice;
			while (s.voiceIdx < slots.length && slots[s.voiceIdx].ms() <= estMs) {
				PlaybackTimeline.VoiceSlot sl = slots[s.voiceIdx++];
				if (sl.ms() < estMs - 200) continue; // 遅れすぎたフレームは捨てる
				Recording.VoiceChunk vc = voice.get(sl.index());
				VoiceHub.Playback pb = s.playbacks.get(vc.speaker());
				if (pb != null) pb.send(vc.opus());
			}
		}
	}
}
