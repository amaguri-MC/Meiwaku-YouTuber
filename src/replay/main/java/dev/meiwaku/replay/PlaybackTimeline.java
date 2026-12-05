package dev.meiwaku.replay;

import dev.meiwaku.core.replay.Recording;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * 再生時刻の計算とゴースト・カメラの補間（MC非依存の純 Java。javac 単体でテストできる）。
 * 時刻の単位は tick（20tick=1秒）。複数クリップは順に1本ずつ再生し、クリップ内の時刻は 0 始まり。
 */
public final class PlaybackTimeline {
	/** カメラの姿（補間済み）。 */
	public record CameraPose(double x, double y, double z, float yaw, float pitch, boolean selfie, float fov) {}

	/** 実体の姿（補間済み）。base は元の EntitySnap（型・名前・フラグなどは base を見る）。 */
	public record GhostPose(int key, Recording.EntitySnap base, double x, double y, double z,
			float yaw, float pitch, float headYaw, float bodyYaw) {}

	/** 声の1フレームを鳴らす時刻（クリップ先頭からのミリ秒）と、元リストでの添字。 */
	public record VoiceSlot(long ms, int index) {}

	/** これ以上離れたら補間せず瞬間移動とみなす距離の2乗。 */
	public static final double TELEPORT_DIST_SQ = 8.0 * 8.0;

	private final List<Recording> clips;
	private final int[] lengths;
	private final int[] starts;
	private final int total;

	private int clip;
	private double time;
	private double prevTime = -1;
	private boolean clipEnded;
	private boolean allFinished;
	private boolean paused;
	private int speed = 1;

	public PlaybackTimeline(List<Recording> clips) {
		this.clips = List.copyOf(clips);
		this.lengths = new int[this.clips.size()];
		this.starts = new int[this.clips.size()];
		int sum = 0;
		for (int i = 0; i < lengths.length; i++) {
			lengths[i] = lengthOf(this.clips.get(i));
			starts[i] = sum;
			sum += lengths[i];
		}
		this.total = sum;
		this.allFinished = this.clips.isEmpty();
	}

	/** クリップの長さ（tick）。durationTicks が信用できなくても、カメラ・フレームの最後まで含める。最低 1。 */
	public static int lengthOf(Recording r) {
		int n = Math.max(r.durationTicks, 1);
		if (!r.camera.isEmpty()) n = Math.max(n, r.camera.get(r.camera.size() - 1).tick() + 1);
		if (!r.frames.isEmpty()) n = Math.max(n, r.frames.get(r.frames.size() - 1).tick() + 1);
		return n;
	}

	// ---- 進行 ----

	/** 1 クライアント tick 分進める（speed 倍）。一時停止中・終了済みなら何もしない。クリップ末尾で止まり clipEnded()=true になる。 */
	public void advance(double ticks) {
		if (allFinished || clipEnded || paused) return;
		prevTime = time;
		time += ticks * speed;
		int len = lengths[clip];
		if (time >= len) {
			time = len;
			clipEnded = true;
		}
	}

	/** 次のクリップへ。無ければ false（全体終了）。 */
	public boolean nextClip() {
		if (clip + 1 >= clips.size()) {
			allFinished = true;
			return false;
		}
		clip++;
		time = 0;
		prevTime = -1;
		clipEnded = false;
		return true;
	}

	public void setPaused(boolean p) { paused = p; }
	public boolean paused() { return paused; }
	public void togglePaused() { paused = !paused; }

	/** 倍速。1 か 2 のみ。 */
	public void setSpeed(int s) { speed = s >= 2 ? 2 : 1; }
	public int speed() { return speed; }
	public void toggleSpeed() { speed = speed == 1 ? 2 : 1; }

	// ---- 参照 ----

	public int clipCount() { return clips.size(); }
	public int clip() { return clip; }
	public Recording recording() { return clips.get(clip); }
	public Recording recording(int i) { return clips.get(i); }
	public int clipLength(int i) { return lengths[i]; }
	public int clipStart(int i) { return starts[i]; }
	public int totalTicks() { return total; }
	/** 現在のクリップ内の時刻（tick、小数）。 */
	public double time() { return time; }
	/** 直前の advance の前の時刻（まだ advance していなければ -1）。 */
	public double prevTime() { return prevTime; }
	/** 動画全体の通し時刻（tick）。 */
	public double totalPosition() { return starts.length == 0 ? 0 : starts[clip] + time; }
	public boolean clipEnded() { return clipEnded; }
	public boolean finished() { return allFinished; }
	public boolean hasNext() { return clip + 1 < clips.size(); }

	// ---- 補間 ----

	/** t 時点のカメラ。カメラ・フレームが無ければ null。 */
	public static CameraPose cameraAt(Recording r, double t) {
		List<Recording.CameraFrame> cf = r.camera;
		int n = cf.size();
		if (n == 0) return null;
		int i = floorIndex(cf, Recording.CameraFrame::tick, t);
		if (i < 0) i = 0;
		Recording.CameraFrame a = cf.get(i);
		if (i + 1 >= n || t <= a.tick()) return pose(a);
		Recording.CameraFrame b = cf.get(i + 1);
		int dt = b.tick() - a.tick();
		if (dt <= 0) return pose(a);
		double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
		if (dx * dx + dy * dy + dz * dz > TELEPORT_DIST_SQ) return pose(a);
		float f = (float) Math.min(1.0, (t - a.tick()) / dt);
		return new CameraPose(
			a.x() + dx * f, a.y() + dy * f, a.z() + dz * f,
			lerpAngle(a.yaw(), b.yaw(), f), a.pitch() + (b.pitch() - a.pitch()) * f,
			a.selfie(), a.fov() + (b.fov() - a.fov()) * f);
	}

	private static CameraPose pose(Recording.CameraFrame a) {
		return new CameraPose(a.x(), a.y(), a.z(), a.yaw(), a.pitch(), a.selfie(), a.fov());
	}

	/**
	 * t 時点の全実体。フレームは 2 種類ある: 偶数 tick = 全実体、奇数 tick = プレイヤーだけ（間引き記録）。
	 * 出現・消滅は全実体フレーム（偶数 tick）だけで決める（直前の全実体フレーム A に居る実体が「居る」。次の全実体フレームで居なければ
	 * その時刻で消える）。位置は実体ごとに、その実体が載っている直前のフレームと直後のフレームの間で補間する
	 * （直後に載っていなければ直前の姿のまま）。
	 */
	public static List<GhostPose> ghostsAt(Recording r, double t) {
		List<Recording.EntityFrame> fr = r.frames;
		int n = fr.size();
		if (n == 0) return List.of();
		int i = floorIndex(fr, Recording.EntityFrame::tick, t);
		int ai = i;
		while (ai >= 0 && (fr.get(ai).tick() & 1) != 0) ai--;
		if (ai < 0) return List.of(); // 最初の全実体フレームより前は誰も居ない
		Recording.EntityFrame a = fr.get(ai);
		int nextFullTick = Integer.MAX_VALUE;
		for (int k = Math.max(i, ai) + 1; k < n; k++) {
			if ((fr.get(k).tick() & 1) == 0) { nextFullTick = fr.get(k).tick(); break; }
		}
		List<GhostPose> out = new ArrayList<>(a.snaps().size());
		for (Recording.EntitySnap sa : a.snaps()) {
			int key = sa.key();
			// 直前（t 以下）で最後にこの実体が載っているフレーム
			Recording.EntitySnap s = sa;
			int pj = ai;
			for (int j = i; j > ai; j--) {
				Recording.EntitySnap f = findKey(fr.get(j), key);
				if (f != null) { s = f; pj = j; break; }
			}
			// 直後（t より後）で最初にこの実体が載っているフレーム（次の全実体フレームまで）
			Recording.EntitySnap nb = null;
			int nt = 0;
			for (int k = Math.max(i, pj) + 1; k < n && fr.get(k).tick() <= nextFullTick; k++) {
				if (fr.get(k).tick() <= t) continue;
				Recording.EntitySnap f = findKey(fr.get(k), key);
				if (f != null) { nb = f; nt = fr.get(k).tick(); break; }
			}
			int pt = fr.get(pj).tick();
			if (nb == null || nt <= pt || t <= pt) {
				out.add(new GhostPose(key, s, s.x(), s.y(), s.z(), s.yaw(), s.pitch(), s.headYaw(), s.bodyYaw()));
				continue;
			}
			double f = Math.max(0, Math.min(1.0, (t - pt) / (nt - pt)));
			double dx = nb.x() - s.x(), dy = nb.y() - s.y(), dz = nb.z() - s.z();
			if (dx * dx + dy * dy + dz * dz > TELEPORT_DIST_SQ) {
				out.add(new GhostPose(key, s, s.x(), s.y(), s.z(), s.yaw(), s.pitch(), s.headYaw(), s.bodyYaw()));
				continue;
			}
			float ff = (float) f;
			out.add(new GhostPose(key, s, s.x() + dx * f, s.y() + dy * f, s.z() + dz * f,
				lerpAngle(s.yaw(), nb.yaw(), ff), s.pitch() + (nb.pitch() - s.pitch()) * ff,
				lerpAngle(s.headYaw(), nb.headYaw(), ff), lerpAngle(s.bodyYaw(), nb.bodyYaw(), ff)));
		}
		return out;
	}

	private static Recording.EntitySnap findKey(Recording.EntityFrame f, int key) {
		for (Recording.EntitySnap s : f.snaps()) if (s.key() == key) return s;
		return null;
	}

	/**
	 * 撮影者本人のゴースト（minecraft:player で name が ownerName）を、カメラが目の位置のすぐ近く（hideDist 未満）に
	 * あるときだけ取り除く。一人称では頭の中が映るのを防ぎ、自撮り・ドローン撮影では残る。cam が null なら何もしない。
	 */
	public static List<GhostPose> hideOwnerNearCamera(List<GhostPose> poses, String ownerName, CameraPose cam, double hideDist) {
		if (cam == null || ownerName == null || ownerName.isEmpty()) return poses;
		List<GhostPose> out = new ArrayList<>(poses.size());
		for (GhostPose g : poses) {
			Recording.EntitySnap b = g.base();
			if ("minecraft:player".equals(b.typeId()) && ownerName.equals(b.name())) {
				double eye = g.y() + ((b.flags() & Recording.FLAG_SNEAK) != 0 ? 1.27 : 1.62);
				double dx = cam.x() - g.x(), dy = cam.y() - eye, dz = cam.z() - g.z();
				if (dx * dx + dy * dy + dz * dz < hideDist * hideDist) continue;
			}
			out.add(g);
		}
		return out;
	}

	/**
	 * ワールド座標 (px,py,pz) を、カメラ（位置 cx,cy,cz・向き yaw,pitch 度・縦 FOV 度）から見た画面座標（0..w, 0..h）へ。
	 * Minecraft の向き: yaw 0 は +Z、右手側は yaw 0 のとき -X。カメラの後ろ・画面の外なら null。
	 */
	public static double[] project(double cx, double cy, double cz, double yawDeg, double pitchDeg, double fovDeg,
			double px, double py, double pz, int w, int h) {
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		double dx = px - cx, dy = py - cy, dz = pz - cz;
		double depth = dx * fx + dy * fy + dz * fz;
		if (depth <= 0.05) return null;
		double tan = Math.tan(Math.toRadians(Math.max(1.0, fovDeg)) / 2.0);
		double ndcX = (dx * rx + dy * ry + dz * rz) / (depth * tan * ((double) w / h));
		double ndcY = (dx * ux + dy * uy + dz * uz) / (depth * tan);
		if (Math.abs(ndcX) > 1.0 || Math.abs(ndcY) > 1.0) return null;
		return new double[] { (ndcX + 1) / 2 * w, (1 - ndcY) / 2 * h };
	}

	/** 角度（度）を最短方向で補間。a から見て b が +180 を超えて離れていても回り込まない。 */
	public static float lerpAngle(float a, float b, float f) {
		float d = wrap(b - a);
		return a + d * f;
	}

	/** -180..180 に丸める。 */
	public static float wrap(float deg) {
		float d = deg % 360f;
		if (d >= 180f) d -= 360f;
		if (d < -180f) d += 360f;
		return d;
	}

	/** prev に最も近い（連続になる）角度へ cur を持ち上げる。カメラの角度が 359→1 で逆回りしないように。 */
	public static double unwrapNear(double prev, double cur) {
		double d = cur - prev;
		d = d % 360.0;
		if (d >= 180.0) d -= 360.0;
		if (d < -180.0) d += 360.0;
		return prev + d;
	}

	// ---- 検索 ----

	/** tick が t 以下の最後の要素の添字（list は tick 昇順）。無ければ -1。 */
	public static <T> int floorIndex(List<T> list, ToIntFunction<T> tickOf, double t) {
		int lo = 0, hi = list.size() - 1, ans = -1;
		while (lo <= hi) {
			int mid = (lo + hi) >>> 1;
			if (tickOf.applyAsInt(list.get(mid)) <= t) { ans = mid; lo = mid + 1; }
			else hi = mid - 1;
		}
		return ans;
	}

	/** tick が tick 以上の最初の要素の添字（list は tick 昇順）。全部小さければ size。 */
	public static <T> int firstAtOrAfter(List<T> list, ToIntFunction<T> tickOf, int tick) {
		int lo = 0, hi = list.size();
		while (lo < hi) {
			int mid = (lo + hi) >>> 1;
			if (tickOf.applyAsInt(list.get(mid)) < tick) lo = mid + 1;
			else hi = mid;
		}
		return lo;
	}

	/**
	 * 声のフレームを鳴らす時刻に直す。同じ話者・同じ tick の n 個目は 20ms ずつずらす（1tick=50ms に 2〜3 フレーム入るため）。
	 * 結果は時刻順。
	 */
	public static VoiceSlot[] voiceSlots(List<Recording.VoiceChunk> voice) {
		VoiceSlot[] out = new VoiceSlot[voice.size()];
		Map<String, Integer> counter = new HashMap<>();
		for (int i = 0; i < out.length; i++) {
			Recording.VoiceChunk v = voice.get(i);
			String k = v.speaker() + "@" + v.tick();
			int j = counter.merge(k, 1, Integer::sum) - 1;
			out[i] = new VoiceSlot(v.tick() * 50L + Math.min(j, 2) * 20L, i);
		}
		List<VoiceSlot> tmp = new ArrayList<>(List.of(out));
		Collections.sort(tmp, (p, q) -> Long.compare(p.ms(), q.ms()));
		return tmp.toArray(new VoiceSlot[0]);
	}

	/** slots（時刻順）のうち ms 以上の最初の添字。 */
	public static int voiceLowerBound(VoiceSlot[] slots, long ms) {
		int lo = 0, hi = slots.length;
		while (lo < hi) {
			int mid = (lo + hi) >>> 1;
			if (slots[mid].ms() < ms) lo = mid + 1;
			else hi = mid;
		}
		return lo;
	}

	/** m:ss 形式（全体時間・経過時間の表示用）。 */
	public static String formatTime(double ticks) {
		int sec = (int) Math.max(0, Math.floor(ticks / 20.0));
		return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
	}

	/** 自撮りだった区間 [開始tick, 終了tick) の一覧（シークバーに印を付ける用）。 */
	public static List<int[]> selfieRanges(Recording r) {
		List<int[]> out = new ArrayList<>();
		int start = -1, last = -1;
		for (Recording.CameraFrame c : r.camera) {
			if (c.selfie()) {
				if (start < 0) start = c.tick();
				last = c.tick();
			} else if (start >= 0) {
				out.add(new int[] { start, c.tick() });
				start = -1;
			}
		}
		if (start >= 0) out.add(new int[] { start, last + 1 });
		return out;
	}
}
