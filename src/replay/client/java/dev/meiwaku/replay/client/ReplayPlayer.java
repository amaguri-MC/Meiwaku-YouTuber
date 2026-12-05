package dev.meiwaku.replay.client;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.core.replay.RecordingIO;
import dev.meiwaku.replay.PlaybackTimeline;
import dev.meiwaku.replay.ReplaySounds;
import dev.meiwaku.replay.net.ReplayChunkPayload;
import dev.meiwaku.replay.net.ReplayExitPayload;
import dev.meiwaku.replay.net.ReplayStartPayload;
import dev.meiwaku.replay.net.ReplaySyncPayload;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;

/**
 * リプレイ視聴のクライアント側エンジン（1 視聴 = 1 Session）。
 * 受信 → 復号 → 読込待ち（ディメンション・チャンク）→ 再生 → 終了カード → 終了、の順。
 * 毎 tick（END_CLIENT_TICK）にカメラ・ゴースト・ブロック・音を進める。
 */
public final class ReplayPlayer {
	enum Phase { RECEIVING, DECODING, LOADING, PLAYING, ENDING }

	/** 終了カードを出す tick 数（2 秒）。 */
	static final int END_CARD_TICKS = 40;
	/** クリップ切替の白フラッシュが消えるまでの tick 数。 */
	static final int FLASH_TICKS = 12;
	/** 読込待ちの最大 tick 数（これを過ぎたら見切りで再生を始める）。 */
	private static final int LOAD_TIMEOUT = 20 * 12;
	/** サーバーから何も届かない最大 tick 数（超えたら終了）。 */
	private static final int RECEIVE_TIMEOUT = 20 * 60;
	private static final int SYNC_INTERVAL = 4;

	static final class Session {
		final String title;
		final long views;
		final byte[][] buffers;
		final int[] filled;
		final int[] commentTicks;
		final String[] commentTexts;
		final int[] commentColors;

		Phase phase = Phase.RECEIVING;
		volatile List<Recording> decoded;
		volatile boolean decodeFailed;
		PlaybackTimeline timeline;
		List<List<int[]>> selfieRanges = List.of();

		Marker cam;
		double camYaw;
		boolean camSnap = true;
		final GhostManager ghosts = new GhostManager();
		final BlockReplayer blocks = new BlockReplayer();

		boolean hudWasHidden;
		CameraType prevCameraType;

		int waitTicks;
		int loadTicks;
		int endTicks;
		int flash;
		int syncCooldown;
		int soundedUpTo = -1;
		PlaybackTimeline.CameraPose lastCamera;
		List<PlaybackTimeline.GhostPose> poses = List.of();

		Session(ReplayStartPayload p) {
			title = p.title();
			views = p.views();
			int n = p.clipBytes().size();
			buffers = new byte[n][];
			filled = new int[n];
			for (int i = 0; i < n; i++) buffers[i] = new byte[Math.max(0, p.clipBytes().get(i))];
			int m = Math.min(p.commentTicks().size(), Math.min(p.commentTexts().size(), p.commentColors().size()));
			commentTicks = new int[m];
			commentTexts = new String[m];
			commentColors = new int[m];
			for (int i = 0; i < m; i++) {
				commentTicks[i] = p.commentTicks().get(i);
				commentTexts[i] = p.commentTexts().get(i);
				commentColors[i] = p.commentColors().get(i);
			}
		}
	}

	private static Session cur;

	static Session current() { return cur; }

	public static boolean active() { return cur != null; }

	// ================= 受信 =================

	static void onStart(Minecraft mc, ReplayStartPayload p) {
		if (cur != null) finish(mc, false);
		Session s = new Session(p);
		cur = s;
		s.hudWasHidden = mc.gui.hud.isHidden();
		if (!s.hudWasHidden) mc.gui.hud.toggle(); // F1 と同じ。手・HUD を消す
		s.prevCameraType = mc.options.getCameraType();
		mc.options.setCameraType(CameraType.FIRST_PERSON);
		ReplayClientState.active = true;
		if (s.buffers.length == 0) { finish(mc, true); return; }
		boolean empty = true;
		for (byte[] b : s.buffers) if (b.length > 0) empty = false;
		if (empty) finish(mc, true);
	}

	static void onChunk(Minecraft mc, ReplayChunkPayload p) {
		Session s = cur;
		if (s == null || s.phase != Phase.RECEIVING) return;
		if (p.clip() < 0 || p.clip() >= s.buffers.length) return;
		byte[] dst = s.buffers[p.clip()];
		int n = Math.min(p.data().length, dst.length - p.offset());
		if (p.offset() < 0 || n <= 0) return;
		System.arraycopy(p.data(), 0, dst, p.offset(), n);
		s.filled[p.clip()] += n;
		s.waitTicks = 0;
		for (int i = 0; i < s.buffers.length; i++) if (s.filled[i] < s.buffers[i].length) return;
		s.phase = Phase.DECODING;
		byte[][] bufs = s.buffers;
		CompletableFuture.runAsync(() -> {
			try {
				List<Recording> out = new ArrayList<>();
				for (byte[] b : bufs) out.add(RecordingIO.read(new ByteArrayInputStream(b)));
				s.decoded = out;
			} catch (Throwable t) {
				Meiwaku.LOG.error("リプレイの録画データの復号に失敗", t);
				s.decodeFailed = true;
			}
		});
	}

	/** サーバーから終了を告げられた。 */
	static void onEnd(Minecraft mc) { finish(mc, false); }

	/** プレイヤー操作（ESC）での終了。 */
	static void requestExit(Minecraft mc) { finish(mc, true); }

	// ================= 毎 tick =================

	static void tick(Minecraft mc) {
		Session s = cur;
		if (s == null) return;
		if (mc.level == null || mc.player == null) return; // ディメンション移動の合間など
		ensureScreen(mc);
		if (s.phase != Phase.RECEIVING && s.phase != Phase.DECODING) ensureCamera(mc, s);

		switch (s.phase) {
			case RECEIVING -> {
				if (++s.waitTicks > RECEIVE_TIMEOUT) finish(mc, true);
			}
			case DECODING -> {
				if (s.decodeFailed) { finish(mc, true); return; }
				List<Recording> clips = s.decoded;
				if (clips == null) return;
				s.timeline = new PlaybackTimeline(clips);
				List<List<int[]>> ranges = new ArrayList<>();
				for (Recording r : clips) ranges.add(PlaybackTimeline.selfieRanges(r));
				s.selfieRanges = ranges;
				enterLoading(s);
				ensureCamera(mc, s);
			}
			case LOADING -> tickLoading(mc, s);
			case PLAYING -> tickPlaying(mc, s);
			case ENDING -> {
				if (++s.endTicks >= END_CARD_TICKS) { finish(mc, true); return; }
				refresh(mc, s);
			}
		}
		if (cur == s) sendSyncIfDue(s, false);
	}

	private static void enterLoading(Session s) {
		s.phase = Phase.LOADING;
		s.loadTicks = 0;
		s.syncCooldown = 0;
		s.camSnap = true;
		s.soundedUpTo = -1;
	}

	private static void tickLoading(Minecraft mc, Session s) {
		Recording r = s.timeline.recording();
		PlaybackTimeline.CameraPose cp = PlaybackTimeline.cameraAt(r, 0);
		if (cp != null) placeCamera(s, cp, true);
		s.loadTicks++;
		ClientLevel lv = mc.level;
		boolean dimOk = r.dimension.equals(lv.dimension().identifier().toString());
		boolean chunkOk = cp == null || lv.hasChunk((int) Math.floor(cp.x()) >> 4, (int) Math.floor(cp.z()) >> 4);
		if ((s.loadTicks >= 6 && dimOk && chunkOk) || s.loadTicks >= LOAD_TIMEOUT) startClip(mc, s);
	}

	private static void startClip(Minecraft mc, Session s) {
		s.phase = Phase.PLAYING;
		s.soundedUpTo = -1;
		s.camSnap = true;
		s.flash = s.timeline.clip() > 0 ? FLASH_TICKS : 0;
		s.blocks.begin(mc.level, s.timeline.recording());
		s.syncCooldown = 0;
	}

	private static void tickPlaying(Minecraft mc, Session s) {
		PlaybackTimeline tl = s.timeline;
		tl.advance(1.0);
		Recording r = tl.recording();
		double t = tl.time();
		ClientLevel lv = mc.level;

		refresh(mc, s);
		s.blocks.update(lv, (int) Math.floor(t));
		playSounds(lv, s, r, (int) Math.floor(t));
		if (s.flash > 0) s.flash--;

		if (tl.clipEnded()) {
			if (tl.hasNext()) {
				s.ghosts.clear();
				s.blocks.restoreAll(lv);
				tl.nextClip();
				enterLoading(s);
				mc.getSoundManager().play(SimpleSoundInstance.forUI(ReplaySounds.SWITCH, 1.0f, 1.0f));
			} else {
				s.phase = Phase.ENDING;
				s.endTicks = 0;
				sendSyncIfDue(s, true);
				mc.getSoundManager().play(SimpleSoundInstance.forUI(ReplaySounds.END, 1.0f, 1.0f));
			}
		}
	}

	/** 現在時刻のカメラとゴーストを反映する（一時停止・終了カード中も毎 tick 呼んで静止させる）。 */
	private static void refresh(Minecraft mc, Session s) {
		Recording r = s.timeline.recording();
		double t = s.timeline.time();
		PlaybackTimeline.CameraPose cp = PlaybackTimeline.cameraAt(r, t);
		if (cp != null) placeCamera(s, cp, false);
		s.poses = PlaybackTimeline.hideOwnerNearCamera(PlaybackTimeline.ghostsAt(r, t), r.ownerName, cp, 1.0);
		s.ghosts.update(mc.level, s.poses);
	}

	private static void playSounds(ClientLevel lv, Session s, Recording r, int upTo) {
		if (upTo <= s.soundedUpTo) return;
		int from = PlaybackTimeline.firstAtOrAfter(r.sounds, Recording.SoundCue::tick, s.soundedUpTo + 1);
		int to = PlaybackTimeline.firstAtOrAfter(r.sounds, Recording.SoundCue::tick, upTo + 1);
		for (int i = from; i < to; i++) {
			Recording.SoundCue c = r.sounds.get(i);
			Identifier id = Identifier.tryParse(c.soundId());
			if (id == null) continue;
			Optional<SoundEvent> ev = BuiltInRegistries.SOUND_EVENT.getOptional(id);
			if (ev.isPresent()) lv.playLocalSound(c.x(), c.y(), c.z(), ev.get(), SoundSource.MASTER, c.volume(), c.pitch(), false);
		}
		s.soundedUpTo = upTo;
	}

	// ================= カメラ・画面 =================

	/** カメラ実体（Marker。目の高さ 0）を置く。snap なら補間せず瞬間移動。 */
	private static void placeCamera(Session s, PlaybackTimeline.CameraPose cp, boolean snap) {
		if (s.cam == null) return;
		double yaw = s.camSnap || snap ? cp.yaw() : PlaybackTimeline.unwrapNear(s.camYaw, cp.yaw());
		s.camYaw = yaw;
		s.cam.setOldPosAndRot();
		s.cam.setPos(cp.x(), cp.y() - s.cam.getEyeHeight(), cp.z());
		s.cam.setYRot((float) yaw);
		s.cam.setXRot(Math.max(-90f, Math.min(90f, cp.pitch())));
		if (s.camSnap || snap) {
			s.cam.setOldPosAndRot();
			s.camSnap = false;
		}
		s.lastCamera = cp;
		ReplayClientState.fov = cp.fov();
	}

	/** カメラ実体を作り、mc のカメラにする（ディメンションが替わったら作り直す）。 */
	private static void ensureCamera(Minecraft mc, Session s) {
		ClientLevel lv = mc.level;
		if (s.cam == null || s.cam.level() != lv) {
			s.cam = new Marker(EntityTypes.MARKER, lv);
			s.camSnap = true;
			if (s.lastCamera != null) placeCamera(s, s.lastCamera, true);
		}
		if (mc.getCameraEntity() != s.cam) mc.setCameraEntity(s.cam);
	}

	private static void ensureScreen(Minecraft mc) {
		if (mc.gui.screen() == null) mc.gui.setScreen(new ReplayScreen());
	}

	// ================= 操作 =================

	static void togglePause() {
		Session s = cur;
		if (s == null || s.phase != Phase.PLAYING) return;
		s.timeline.togglePaused();
		sendSyncIfDue(s, true);
	}

	static void toggleSpeed() {
		Session s = cur;
		if (s == null || s.timeline == null) return;
		s.timeline.toggleSpeed();
		sendSyncIfDue(s, true);
	}

	// ================= サーバーへ位置を知らせる =================

	private static void sendSyncIfDue(Session s, boolean force) {
		if (s.timeline == null) return;
		if (!force && s.syncCooldown-- > 0) return;
		s.syncCooldown = SYNC_INTERVAL;
		int state = switch (s.phase) {
			case PLAYING -> s.timeline.paused() ? ReplaySyncPayload.PAUSED : ReplaySyncPayload.PLAYING;
			case ENDING -> ReplaySyncPayload.PAUSED;
			default -> ReplaySyncPayload.LOADING;
		};
		int tick = s.phase == Phase.LOADING ? 0 : (int) Math.floor(s.timeline.time());
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null) return;
		ClientPlayNetworking.send(new ReplaySyncPayload(s.timeline.clip(), tick, state, s.timeline.speed()));
	}

	// ================= 終了 =================

	/** 視聴を終えて見た目を元に戻す。notifyServer ならサーバーへ終了を伝える（サーバー側が元の位置・モードへ戻す）。 */
	static void finish(Minecraft mc, boolean notifyServer) {
		Session s = cur;
		if (s == null) return;
		cur = null;
		ReplayClientState.reset();
		try { s.ghosts.clear(); } catch (RuntimeException e) { Meiwaku.LOG.warn("ghost clear", e); }
		try { s.blocks.restoreAll(mc.level); } catch (RuntimeException e) { Meiwaku.LOG.warn("block restore", e); }
		if (mc.player != null) mc.setCameraEntity(mc.player);
		if (s.prevCameraType != null) mc.options.setCameraType(s.prevCameraType);
		if (mc.gui.hud.isHidden() != s.hudWasHidden) mc.gui.hud.toggle();
		if (mc.gui.screen() instanceof ReplayScreen) mc.gui.setScreen(null);
		if (notifyServer && mc.getConnection() != null) ClientPlayNetworking.send(new ReplayExitPayload());
	}
}
