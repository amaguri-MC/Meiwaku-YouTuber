package dev.meiwaku.camera.rec;

import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.SdCardItem;
import dev.meiwaku.camera.TimeFmt;
import dev.meiwaku.camera.net.RecStatePayload;
import dev.meiwaku.camera.net.StandCountPayload;
import dev.meiwaku.camera.net.ViewPayload;
import dev.meiwaku.camera.stand.CameraStandEntity;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.MeiwakuComponents;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.core.replay.RecordingStore;
import dev.meiwaku.core.voice.VoiceHub;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 録画の司令塔（サーバースレッド専用。声だけは音声スレッドから {@link #MIC} 経由で受ける）。 */
public final class CameraService {
	public enum StopReason { MANUAL, FULL, DEATH, LOGOUT, DROPPED, DIMENSION, SERVER_STOP, SD_REMOVED, STAND_GONE }

	/** クライアントが送ってきた実際のカメラ（録画中、毎 tick）。stamp = 受け取ったサーバー tick。 */
	record View(double x, double y, double z, float yaw, float pitch, float fov, int perspective, int stamp) {}

	/** 遠隔録画ボタンが届く範囲（ブロック）。 */
	public static final double REMOTE_RANGE = 48.0;

	/** 音声スレッドから受けた声の1フレーム。 */
	record MicFrame(UUID speaker, byte[] opus, boolean whispering) {}

	/** 録画者（UUID）→ 録画。挿入順。 */
	private static final Map<UUID, ClipRecorder> RECORDERS = new LinkedHashMap<>();
	/** 最新のカメラ（クライアントから受けた値）。 */
	private static final Map<UUID, View> VIEWS = new HashMap<>();
	private static final Map<UUID, Integer> LAST_REMOTE = new HashMap<>();
	private static final Map<UUID, Integer> LAST_TOGGLE = new HashMap<>();
	private static final Queue<MicFrame> MIC = new ConcurrentLinkedQueue<>();
	private static final AtomicInteger MIC_SIZE = new AtomicInteger();
	private static final int MIC_QUEUE_MAX = 6000;
	/** 録画中の人数（Mixin など別スレッドから軽く見るための値）。 */
	private static volatile int activeCount;

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ViewPayload.TYPE, ViewPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StandCountPayload.TYPE, StandCountPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RecStatePayload.TYPE, RecStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ViewPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			if (!RECORDERS.containsKey(p.getUUID())) return; // 録画中だけ使う
			VIEWS.put(p.getUUID(), new View(payload.x(), payload.y(), payload.z(), payload.yaw(), payload.pitch(),
				payload.fov(), payload.perspective(), p.level().getServer().getTickCount()));
		});

		ServerTickEvents.END_SERVER_TICK.register(CameraService::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			stop(id, StopReason.LOGOUT);
			VIEWS.remove(id);
			LAST_TOGGLE.remove(id);
			LAST_REMOTE.remove(id);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (UUID id : new ArrayList<>(RECORDERS.keySet())) stop(id, StopReason.SERVER_STOP);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			RECORDERS.clear();
			VIEWS.clear();
			LAST_REMOTE.clear();
			LAST_TOGGLE.clear();
			MIC.clear();
			MIC_SIZE.set(0);
			activeCount = 0;
		});

		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> onChat(sender, message.signedContent()));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0.0F && !entity.isDeadOrDying() && entity instanceof ServerPlayer p && RECORDERS.containsKey(p.getUUID())) {
				float intensity = Math.max(0.5F, Math.min(3.0F, taken / 4.0F));
				PrankEvents.fire(new PrankEvent(p.level(), PrankType.PLAYER_HURT, p.position().add(0.0, 1.0, 0.0), p.getUUID(), null, intensity, ""));
			}
		});
		// 死ぬ直前（持ち物が落ちる前）に撮れ高を記録して録画を止める
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damage) -> {
			if (entity instanceof ServerPlayer p && RECORDERS.containsKey(p.getUUID())) {
				PrankEvents.fire(PrankEvent.of(p.level(), PrankType.PLAYER_DEATH, p.position().add(0.0, 1.0, 0.0), p.getUUID()));
				stop(p.getUUID(), StopReason.DEATH);
			}
			return true;
		});
		PrankEvents.register(CameraService::onPrank);
		dev.meiwaku.core.npc.NpcSpeech.register(CameraService::onNpcSpeech);
		VoiceHub.onMic((speaker, opus, whispering) -> {
			if (activeCount == 0 || MIC_SIZE.get() >= MIC_QUEUE_MAX) return; // 音声スレッド。MC の状態には触らない
			MIC.add(new MicFrame(speaker, opus.clone(), whispering));
			MIC_SIZE.incrementAndGet();
		});
	}

	// ---- 状態の問い合わせ ----

	public static boolean isRecording(ServerPlayer p) { return RECORDERS.containsKey(p.getUUID()); }

	/** 録画が1つでも動いているか（Mixin の足切り用）。 */
	public static boolean active() { return activeCount > 0; }

	static View viewOf(UUID id) { return VIEWS.get(id); }

	// ---- 開始／停止 ----

	/** カメラの右クリック。録画中なら停止、そうでなければ開始。 */
	public static void toggle(ServerPlayer p) {
		int now = p.level().getServer().getTickCount();
		Integer last = LAST_TOGGLE.get(p.getUUID());
		if (last != null && now - last < 8) return; // 押しっぱなしの連打よけ
		LAST_TOGGLE.put(p.getUUID(), now);
		if (RECORDERS.containsKey(p.getUUID())) stop(p.getUUID(), StopReason.MANUAL);
		else start(p);
	}

	private static void start(ServerPlayer p) {
		ItemStack sd = null;
		boolean anySd = false;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.getItem() != CameraItems.SD_CARD) continue;
			anySd = true;
			if (SdCardItem.remaining(s) > 0) { sd = s; break; }
		}
		if (sd == null) {
			shout(p, Component.translatable(anySd ? "meiwaku.camera.sd_full_title" : "meiwaku.camera.no_sd_title"),
				Component.translatable(anySd ? "meiwaku.camera.sd_full_sub" : "meiwaku.camera.no_sd_sub"));
			playSound(p, CameraItems.SD_FULL);
			return;
		}
		ClipRecorder r = new ClipRecorder(p, sd);
		RECORDERS.put(p.getUUID(), r);
		activeCount = RECORDERS.size();
		r.sendState(true);
		playSound(p, CameraItems.REC_START);
		p.sendOverlayMessage(Component.translatable("meiwaku.camera.rec_started").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
	}

	static void stop(UUID id, StopReason reason) {
		ClipRecorder r = RECORDERS.remove(id);
		activeCount = RECORDERS.size();
		if (r == null) return;
		finish(r, reason);
	}

	private static void finish(ClipRecorder r, StopReason reason) {
		if (r.stand != null) { finishStand(r, reason); return; }
		ServerPlayer p = r.player;
		MinecraftServer server = r.level.getServer();
		r.sendState(false);
		Recording rec = r.rec;
		rec.durationTicks = r.tick;
		boolean saved = false;
		if (rec.durationTicks >= 10) {
			ItemStack sd = findSd(p, r);
			if (sd != null) {
				List<UUID> clips = new ArrayList<>(sd.getOrDefault(MeiwakuComponents.CLIPS, List.of()));
				clips.add(rec.id);
				sd.set(MeiwakuComponents.CLIPS, List.copyOf(clips));
				sd.set(MeiwakuComponents.USED_TICKS, SdCardItem.used(sd) + rec.durationTicks);
				var future = RecordingStore.save(server, rec);
				if (reason == StopReason.SERVER_STOP) future.join(); // 終了処理中は保存を待つ
				saved = true;
			} else {
				Meiwaku.LOG.warn("録画 {} の保存先 SD が見つからず破棄した", rec.id);
			}
		}
		if (reason == StopReason.LOGOUT || reason == StopReason.SERVER_STOP) return;
		SoundEvent snd = reason == StopReason.FULL ? CameraItems.SD_FULL : CameraItems.REC_STOP;
		playSound(p, snd);
		if (reason == StopReason.DEATH) return;
		String time = TimeFmt.mmss(rec.durationTicks);
		String text = switch (reason) {
			case FULL -> "SDカードがいっぱい！録画を止めた";
			case DROPPED -> "カメラが持ち物から無くなったので録画を止めた";
			case DIMENSION -> "ディメンション移動で録画を止めた";
			default -> "録画を保存した";
		};
		p.sendOverlayMessage(Component.literal(saved ? text + "（" + time + "）" : "録画できなかった（SDカードが無い）")
			.withStyle(saved ? ChatFormatting.YELLOW : ChatFormatting.RED));
	}

	// ---- カメラスタンドと遠隔録画ボタン ----

	/** スタンドが録画中か。 */
	public static boolean isStandRecording(CameraStandEntity s) { return RECORDERS.containsKey(s.getUUID()); }

	/** スタンドの録画を止める（録画中でなければ何もしない）。SD に保存してから返る。 */
	public static void stopStand(CameraStandEntity s) { stop(s.getUUID(), StopReason.MANUAL); }

	/** スタンドの録画を始める。0=開始 1=SD無し 2=SDいっぱい 3=すでに録画中。 */
	static int startStand(CameraStandEntity s) {
		if (RECORDERS.containsKey(s.getUUID())) return 3;
		ItemStack sd = s.sd();
		if (sd.getItem() != CameraItems.SD_CARD) return 1;
		if (SdCardItem.remaining(sd) <= 0) return 2;
		RECORDERS.put(s.getUUID(), new ClipRecorder(s, sd));
		activeCount = RECORDERS.size();
		s.setRecording(true);
		playAt(s.level(), s.position(), CameraItems.REC_START);
		Meiwaku.LOG.info("スタンド録画開始 stand={} owner={} sdRemaining={}", s.getUUID(), s.owner(), SdCardItem.remaining(sd));
		sendStandCount(s.level().getServer(), s.owner());
		return 0;
	}

	/** 遠隔録画ボタン。範囲内の自分のスタンドのどれかが録画中なら全部止め、無ければ全部始める。 */
	public static void remoteToggle(ServerPlayer p) {
		int now = p.level().getServer().getTickCount();
		Integer last = LAST_REMOTE.get(p.getUUID());
		if (last != null && now - last < 8) return;
		LAST_REMOTE.put(p.getUUID(), now);
		double lim = REMOTE_RANGE * REMOTE_RANGE;
		// AABB 検索の取りこぼしを避け、レベル内の全実体から探す（スタンドは少数）
		List<Entity> found = new ArrayList<>();
		for (Entity e : p.level().getAllEntities()) {
			if (e instanceof CameraStandEntity cs && !cs.isRemoved() && p.getUUID().equals(cs.owner()) && cs.distanceToSqr(p) <= lim) found.add(cs);
		}
		if (found.isEmpty()) {
			p.sendOverlayMessage(Component.translatable("meiwaku.camera.remote.none").withStyle(ChatFormatting.RED));
			return;
		}
		boolean any = false;
		for (Entity e : found) any |= isStandRecording((CameraStandEntity) e);
		if (any) {
			int n = 0;
			for (Entity e : found) {
				CameraStandEntity s = (CameraStandEntity) e;
				if (isStandRecording(s)) { stopStand(s); n++; }
			}
			playSound(p, CameraItems.REC_STOP);
			p.sendOverlayMessage(Component.translatable("meiwaku.camera.remote.stopped", n).withStyle(ChatFormatting.YELLOW));
			return;
		}
		int started = 0, noSd = 0, full = 0;
		for (Entity e : found) {
			switch (startStand((CameraStandEntity) e)) {
				case 0 -> started++;
				case 1 -> noSd++;
				case 2 -> full++;
				default -> { }
			}
		}
		Meiwaku.LOG.info("遠隔録画 player={} stands={} 開始={} SD無し={} 満杯={}", p.getName().getString(), found.size(), started, noSd, full);
		if (started > 0) {
			playSound(p, CameraItems.REC_START);
			Component msg = (noSd + full) == 0
				? Component.translatable("meiwaku.camera.remote.started", started)
				: Component.translatable("meiwaku.camera.remote.started_partial", started, noSd + full);
			p.sendOverlayMessage(msg.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		} else {
			playSound(p, CameraItems.SD_FULL);
			p.sendOverlayMessage(Component.translatable(noSd > 0 ? "meiwaku.camera.remote.no_sd" : "meiwaku.camera.remote.all_full")
				.withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		}
	}

	/** 持ち主に、録画中のスタンドの台数を知らせる（HUD 用）。 */
	static void sendStandCount(MinecraftServer server, UUID owner) {
		if (owner == null) return;
		ServerPlayer p = server.getPlayerList().getPlayer(owner);
		if (p == null) return;
		int n = 0;
		for (ClipRecorder r : RECORDERS.values()) if (r.stand != null && owner.equals(r.rec.owner)) n++;
		ServerPlayNetworking.send(p, new StandCountPayload(n));
	}

	private static void finishStand(ClipRecorder r, StopReason reason) {
		CameraStandEntity stand = r.stand;
		MinecraftServer server = r.level.getServer();
		Recording rec = r.rec;
		rec.durationTicks = r.tick;
		stand.setRecording(false);
		sendStandCount(server, stand.owner());
		boolean saved = false;
		if (rec.durationTicks >= 10 && stand.sd() == r.sd) {
			ItemStack sd = r.sd;
			List<UUID> clips = new ArrayList<>(sd.getOrDefault(MeiwakuComponents.CLIPS, List.of()));
			clips.add(rec.id);
			sd.set(MeiwakuComponents.CLIPS, List.copyOf(clips));
			sd.set(MeiwakuComponents.USED_TICKS, SdCardItem.used(sd) + rec.durationTicks);
			var future = RecordingStore.save(server, rec);
			if (reason == StopReason.SERVER_STOP) future.join();
			saved = true;
		} else if (rec.durationTicks >= 10) {
			Meiwaku.LOG.warn("スタンドの録画 {} の保存先 SD が無く破棄した", rec.id);
		}
		if (reason == StopReason.SERVER_STOP) return;
		playAt(r.level, stand.position(), reason == StopReason.FULL ? CameraItems.SD_FULL : CameraItems.REC_STOP);
		ServerPlayer owner = stand.owner() == null ? null : server.getPlayerList().getPlayer(stand.owner());
		if (owner != null && (reason == StopReason.FULL || reason == StopReason.SD_REMOVED || !saved)) {
			owner.sendOverlayMessage(Component.translatable(reason == StopReason.FULL ? "meiwaku.camera.stand.full" : "meiwaku.camera.stand.lost")
				.withStyle(ChatFormatting.RED));
		}
	}

	private static void playAt(net.minecraft.world.level.Level level, net.minecraft.world.phys.Vec3 pos, SoundEvent sound) {
		level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** 録画の保存先 SD。開始時の SD がまだ持ち物にあればそれ、無ければ入る SD を探す。 */
	private static ItemStack findSd(ServerPlayer p, ClipRecorder r) {
		ItemStack fallback = null;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s == r.sd) return s;
			if (fallback == null && s.getItem() == CameraItems.SD_CARD && SdCardItem.remaining(s) >= r.rec.durationTicks) fallback = s;
		}
		return fallback;
	}

	/** 大きなタイトルで知らせる。 */
	private static void shout(ServerPlayer p, Component title, Component subtitle) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 40, 10));
		p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		p.connection.send(new ClientboundSetTitleTextPacket(title.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
	}

	private static void playSound(ServerPlayer p, SoundEvent sound) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	// ---- 毎 tick ----

	private static void tick(MinecraftServer server) {
		if (RECORDERS.isEmpty()) {
			if (MIC_SIZE.get() > 0) { MIC.clear(); MIC_SIZE.set(0); }
			return;
		}
		List<MicFrame> frames = new ArrayList<>();
		MicFrame f;
		while ((f = MIC.poll()) != null) { MIC_SIZE.decrementAndGet(); frames.add(f); }
		for (ClipRecorder r : new ArrayList<>(RECORDERS.values())) {
			// 声は tick の頭で（カメラ位置は前 tick の値）格納してから 1 tick 進める
			for (MicFrame m : frames) {
				ServerPlayer speaker = server.getPlayerList().getPlayer(m.speaker());
				if (speaker != null) r.addVoice(m, speaker);
			}
			StopReason reason = r.tick();
			if (reason != null) stop(r.key(), reason);
		}
	}

	// ---- 別の仕組みからの入口 ----

	private static void onChat(ServerPlayer sender, String text) {
		for (ClipRecorder r : RECORDERS.values()) {
			if (sender.level() != r.level) continue;
			if (sender.position().distanceToSqr(r.anchor()) > ClipRecorder.EVENT_RANGE * ClipRecorder.EVENT_RANGE) continue;
			r.addChat(sender, text);
		}
	}

	/** NpcSpeech から（サーバースレッド）。範囲内の全録画に足す。 */
	private static void onNpcSpeech(Entity speaker, String text) {
		if (RECORDERS.isEmpty() || text == null || text.isEmpty()) return;
		for (ClipRecorder r : RECORDERS.values()) r.addNpcSpeech(speaker, text);
	}

	private static void onPrank(PrankEvent e) {
		for (ClipRecorder r : new ArrayList<>(RECORDERS.values())) {
			if (e.level() == r.level) r.addPrank(e);
		}
	}

	/** Mixin（ServerLevel の音）から。サーバースレッドで呼ばれたものだけ記録。 */
	public static void onSound(ServerLevel level, double x, double y, double z, String soundId, float volume, float pitch) {
		if (RECORDERS.isEmpty() || !level.getServer().isSameThread()) return;
		if (soundId.equals("meiwaku:camera.rec_start") || soundId.equals("meiwaku:camera.rec_stop") || soundId.equals("meiwaku:camera.sd_full")) return; // カメラ自身のピッ音は撮らない（ドローンの音は撮る）
		double lim = ClipRecorder.EVENT_RANGE * ClipRecorder.EVENT_RANGE;
		for (ClipRecorder r : RECORDERS.values()) {
			if (r.level != level) continue;
			if (r.camPos.distanceToSqr(x, y, z) > lim) continue;
			r.addSound(soundId, x, y, z, volume, pitch);
		}
	}

	/** Mixin（Level#setBlock）から。サーバースレッドで呼ばれたものだけ記録。 */
	public static void onBlock(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
		if (RECORDERS.isEmpty() || !level.getServer().isSameThread()) return;
		double lim = ClipRecorder.EVENT_RANGE * ClipRecorder.EVENT_RANGE;
		String oldStr = null, newStr = null;
		for (ClipRecorder r : RECORDERS.values()) {
			if (r.level != level || r.rec.blocks.size() >= ClipRecorder.MAX_BLOCK_CHANGES) continue;
			Vec3 c = r.camPos;
			double dx = pos.getX() + 0.5 - c.x, dy = pos.getY() + 0.5 - c.y, dz = pos.getZ() + 0.5 - c.z;
			if (dx * dx + dy * dy + dz * dz > lim) continue;
			if (oldStr == null) { oldStr = BlockStateParser.serialize(oldState); newStr = BlockStateParser.serialize(newState); }
			r.rec.blocks.add(new Recording.BlockChange(r.tick, pos.getX(), pos.getY(), pos.getZ(), oldStr, newStr));
		}
	}

	private CameraService() {}
}
