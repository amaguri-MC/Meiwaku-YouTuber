import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.replay.CommentLanes;
import dev.meiwaku.replay.PlaybackTimeline;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * PlaybackTimeline / CommentLanes の単体テスト（MC 非依存）。
 * 実行: tools/replay/test/run.sh （javac + java。Recording.java と本体2ファイルだけをコンパイルする）
 */
public class PlaybackTimelineTest {
	static int failed = 0;

	static void check(boolean ok, String msg) {
		if (!ok) { failed++; System.out.println("FAIL: " + msg); }
	}

	static void near(double a, double b, double eps, String msg) {
		check(Math.abs(a - b) <= eps, msg + " (" + a + " vs " + b + ")");
	}

	static Recording.EntitySnap snap(int key, double x, double y, double z, float yaw) {
		return new Recording.EntitySnap(key, "minecraft:player", "p" + key, "", x, y, z, yaw, 0f, yaw, yaw, 0, "", -1);
	}

	static Recording clip(int duration) {
		Recording r = new Recording();
		r.id = UUID.randomUUID();
		r.durationTicks = duration;
		return r;
	}

	public static void main(String[] args) {
		lengths();
		advanceAndClips();
		pauseAndSpeed();
		cameraInterp();
		ghostInterp();
		angles();
		search();
		voice();
		selfie();
		lanes();
		hideOwner();
		projection();
		playersEveryTick();
		System.out.println(failed == 0 ? "ALL OK" : failed + " FAILED");
		if (failed != 0) System.exit(1);
	}

	static void lengths() {
		Recording r = clip(0);
		check(PlaybackTimeline.lengthOf(r) == 1, "empty clip length is 1");
		r = clip(40);
		check(PlaybackTimeline.lengthOf(r) == 40, "duration used");
		r.camera.add(new Recording.CameraFrame(99, 0, 0, 0, 0, 0, false, 70));
		check(PlaybackTimeline.lengthOf(r) == 100, "camera extends length");
		r.frames.add(new Recording.EntityFrame(149, List.of()));
		check(PlaybackTimeline.lengthOf(r) == 150, "frames extend length");
	}

	static void advanceAndClips() {
		PlaybackTimeline tl = new PlaybackTimeline(List.of(clip(10), clip(5)));
		check(tl.totalTicks() == 15, "total 15");
		check(tl.clipStart(1) == 10, "clip 1 starts at 10");
		check(!tl.finished(), "not finished");
		for (int i = 0; i < 9; i++) tl.advance(1);
		near(tl.time(), 9, 1e-9, "t=9");
		near(tl.prevTime(), 8, 1e-9, "prev=8");
		check(!tl.clipEnded(), "clip not ended at 9");
		tl.advance(1);
		check(tl.clipEnded(), "clip ended at 10");
		near(tl.time(), 10, 1e-9, "t clamped 10");
		tl.advance(1);
		near(tl.time(), 10, 1e-9, "no advance after end");
		check(tl.hasNext(), "has next");
		check(tl.nextClip(), "next clip ok");
		check(tl.clip() == 1 && tl.time() == 0 && !tl.clipEnded(), "second clip reset");
		near(tl.totalPosition(), 10, 1e-9, "total position at second clip start");
		for (int i = 0; i < 5; i++) tl.advance(1);
		check(tl.clipEnded(), "second clip ended");
		near(tl.totalPosition(), 15, 1e-9, "total position at end");
		check(!tl.nextClip(), "no more clips");
		check(tl.finished(), "finished");
		PlaybackTimeline empty = new PlaybackTimeline(List.of());
		check(empty.finished(), "empty timeline finished");
	}

	static void pauseAndSpeed() {
		PlaybackTimeline tl = new PlaybackTimeline(List.of(clip(100)));
		tl.setPaused(true);
		tl.advance(1);
		near(tl.time(), 0, 1e-9, "paused does not advance");
		tl.togglePaused();
		tl.advance(1);
		near(tl.time(), 1, 1e-9, "resumed");
		tl.toggleSpeed();
		check(tl.speed() == 2, "speed 2");
		tl.advance(1);
		near(tl.time(), 3, 1e-9, "2x advance");
		tl.setSpeed(7);
		check(tl.speed() == 2, "speed clamped to 2");
		tl.setSpeed(1);
		check(tl.speed() == 1, "speed 1");
		tl.setSpeed(2);
		for (int i = 0; i < 100; i++) tl.advance(1);
		check(tl.clipEnded(), "2x reaches end");
		near(tl.time(), 100, 1e-9, "clamped at length with 2x");
	}

	static void cameraInterp() {
		Recording r = clip(20);
		check(PlaybackTimeline.cameraAt(r, 3) == null, "no camera -> null");
		r.camera.add(new Recording.CameraFrame(0, 0, 64, 0, 350f, 10f, false, 60f));
		r.camera.add(new Recording.CameraFrame(10, 4, 66, 2, 10f, 20f, true, 80f));
		PlaybackTimeline.CameraPose p = PlaybackTimeline.cameraAt(r, 5);
		near(p.x(), 2, 1e-6, "cam x mid");
		near(p.y(), 65, 1e-6, "cam y mid");
		near(p.z(), 1, 1e-6, "cam z mid");
		near(PlaybackTimeline.wrap(p.yaw()), 0f, 1e-3, "cam yaw wraps through 0 not 180");
		near(p.pitch(), 15, 1e-6, "cam pitch mid");
		near(p.fov(), 70, 1e-6, "cam fov mid");
		check(!p.selfie(), "selfie flag from earlier frame");
		p = PlaybackTimeline.cameraAt(r, 10);
		near(p.x(), 4, 1e-9, "cam at last frame");
		check(p.selfie(), "selfie at last frame");
		p = PlaybackTimeline.cameraAt(r, 99);
		near(p.x(), 4, 1e-9, "cam holds after last");
		p = PlaybackTimeline.cameraAt(r, -5);
		near(p.x(), 0, 1e-9, "cam holds before first");
		// 瞬間移動は補間しない
		Recording j = clip(20);
		j.camera.add(new Recording.CameraFrame(0, 0, 0, 0, 0, 0, false, 70));
		j.camera.add(new Recording.CameraFrame(10, 500, 0, 0, 0, 0, false, 70));
		near(PlaybackTimeline.cameraAt(j, 5).x(), 0, 1e-9, "cam teleport not interpolated");
	}

	static void ghostInterp() {
		Recording r = clip(20);
		check(PlaybackTimeline.ghostsAt(r, 1).isEmpty(), "no frames -> empty");
		r.frames.add(new Recording.EntityFrame(2, List.of(snap(1, 0, 0, 0, 350f), snap(2, 100, 0, 0, 0f))));
		r.frames.add(new Recording.EntityFrame(4, List.of(snap(1, 2, 0, 4, 10f), snap(3, 7, 0, 7, 0f))));
		check(PlaybackTimeline.ghostsAt(r, 1).isEmpty(), "before first frame nobody");
		List<PlaybackTimeline.GhostPose> g = PlaybackTimeline.ghostsAt(r, 3);
		check(g.size() == 2, "mid: key1 and key2 (key3 not yet) -> " + g.size());
		PlaybackTimeline.GhostPose g1 = find(g, 1);
		near(g1.x(), 1, 1e-6, "ghost1 x mid");
		near(g1.z(), 2, 1e-6, "ghost1 z mid");
		near(PlaybackTimeline.wrap(g1.yaw()), 0f, 1e-3, "ghost1 yaw shortest path");
		PlaybackTimeline.GhostPose g2 = find(g, 2);
		near(g2.x(), 100, 1e-9, "ghost2 stays at last pose until it disappears");
		g = PlaybackTimeline.ghostsAt(r, 4);
		check(g.size() == 2 && find(g, 2) == null && find(g, 3) != null, "at frame 4: key2 gone, key3 here");
		g = PlaybackTimeline.ghostsAt(r, 50);
		check(g.size() == 2, "after last frame the last frame stays");
		// 瞬間移動
		Recording t = clip(20);
		t.frames.add(new Recording.EntityFrame(0, List.of(snap(1, 0, 0, 0, 0f))));
		t.frames.add(new Recording.EntityFrame(2, List.of(snap(1, 300, 0, 0, 0f))));
		near(find(PlaybackTimeline.ghostsAt(t, 1), 1).x(), 0, 1e-9, "ghost teleport not interpolated");
		// 先頭フレームちょうど
		g = PlaybackTimeline.ghostsAt(r, 2);
		near(find(g, 1).x(), 0, 1e-9, "exactly first frame");
	}

	static PlaybackTimeline.GhostPose find(List<PlaybackTimeline.GhostPose> l, int key) {
		for (PlaybackTimeline.GhostPose p : l) if (p.key() == key) return p;
		return null;
	}

	static void angles() {
		near(PlaybackTimeline.lerpAngle(350, 10, 0.5f), 360f, 1e-3, "lerpAngle 350->10 mid is 360");
		near(PlaybackTimeline.lerpAngle(10, 350, 0.5f), 0f, 1e-3, "lerpAngle 10->350 mid is 0");
		near(PlaybackTimeline.lerpAngle(0, 90, 0.5f), 45f, 1e-3, "lerpAngle plain");
		near(PlaybackTimeline.wrap(540f), -180f, 1e-3, "wrap 540");
		near(PlaybackTimeline.wrap(-190f), 170f, 1e-3, "wrap -190");
		near(PlaybackTimeline.unwrapNear(359, 1), 361, 1e-9, "unwrapNear up");
		near(PlaybackTimeline.unwrapNear(361, 359), 359, 1e-9, "unwrapNear back");
		near(PlaybackTimeline.unwrapNear(0, -170), -170, 1e-9, "unwrapNear negative");
	}

	static void search() {
		List<Recording.SoundCue> s = new ArrayList<>();
		for (int t : new int[] { 0, 3, 3, 8, 20 }) s.add(new Recording.SoundCue(t, "x", 0, 0, 0, 1, 1));
		check(PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 0) == 0, "firstAtOrAfter 0");
		check(PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 3) == 1, "firstAtOrAfter 3");
		check(PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 4) == 3, "firstAtOrAfter 4");
		check(PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 21) == 5, "firstAtOrAfter beyond");
		check(PlaybackTimeline.floorIndex(s, Recording.SoundCue::tick, 7.5) == 2, "floorIndex 7.5");
		check(PlaybackTimeline.floorIndex(s, Recording.SoundCue::tick, -1) == -1, "floorIndex before");
		// (emitted, upTo] の範囲で発火する想定: 3 を含み 8 を含まない
		int from = PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 1);
		int to = PlaybackTimeline.firstAtOrAfter(s, Recording.SoundCue::tick, 8);
		check(to - from == 2, "cues in ticks 1..7 are the two at 3");
	}

	static void voice() {
		UUID a = UUID.randomUUID(), b = UUID.randomUUID();
		List<Recording.VoiceChunk> v = new ArrayList<>();
		v.add(new Recording.VoiceChunk(2, a, 0, 0, 0, new byte[] { 1 }));
		v.add(new Recording.VoiceChunk(2, a, 0, 0, 0, new byte[] { 2 }));
		v.add(new Recording.VoiceChunk(2, a, 0, 0, 0, new byte[] { 3 }));
		v.add(new Recording.VoiceChunk(2, b, 0, 0, 0, new byte[] { 4 }));
		v.add(new Recording.VoiceChunk(0, b, 0, 0, 0, new byte[] { 5 }));
		PlaybackTimeline.VoiceSlot[] s = PlaybackTimeline.voiceSlots(v);
		check(s.length == 5, "5 slots");
		for (int i = 1; i < s.length; i++) check(s[i - 1].ms() <= s[i].ms(), "sorted by ms");
		check(s[0].ms() == 0 && v.get(s[0].index()).opus()[0] == 5, "earliest is tick 0");
		long[] want = { 100, 120, 140 };
		int k = 0;
		for (PlaybackTimeline.VoiceSlot x : s) if (v.get(x.index()).speaker().equals(a)) check(x.ms() == want[k++], "speaker a spaced by 20ms");
		check(PlaybackTimeline.voiceLowerBound(s, 0) == 0, "lowerBound 0");
		check(PlaybackTimeline.voiceLowerBound(s, 101) == 3, "lowerBound 101 -> " + PlaybackTimeline.voiceLowerBound(s, 101));
		check(PlaybackTimeline.voiceLowerBound(s, 10_000) == 5, "lowerBound past end");
	}

	static void selfie() {
		Recording r = clip(30);
		boolean[] self = { false, true, true, false, false, true, true };
		for (int i = 0; i < self.length; i++) r.camera.add(new Recording.CameraFrame(i, 0, 0, 0, 0, 0, self[i], 70));
		List<int[]> rg = PlaybackTimeline.selfieRanges(r);
		check(rg.size() == 2, "two selfie ranges");
		check(rg.get(0)[0] == 1 && rg.get(0)[1] == 3, "first range 1..3");
		check(rg.get(1)[0] == 5 && rg.get(1)[1] == 7, "last range closes at last+1");
		check(PlaybackTimeline.formatTime(0).equals("0:00"), "time 0:00");
		check(PlaybackTimeline.formatTime(20 * 75 + 5).equals("1:15"), "time 1:15");
		check(PlaybackTimeline.formatTime(-4).equals("0:00"), "time negative");
	}

	/** 偶数 tick = 全実体、奇数 tick = プレイヤーだけ。奇数フレームに載っていない実体を消えたと扱わない。 */
	static void playersEveryTick() {
		Recording r = clip(20);
		Recording.EntitySnap npc = new Recording.EntitySnap(9, "meiwaku:npc", "n", "", 50, 0, 0, 0f, 0f, 0f, 0f, 0, "", -1);
		Recording.EntitySnap npc4 = new Recording.EntitySnap(9, "meiwaku:npc", "n", "", 54, 0, 0, 0f, 0f, 0f, 0f, 0, "", -1);
		r.frames.add(new Recording.EntityFrame(0, List.of(snap(1, 0, 0, 0, 0f), npc)));
		r.frames.add(new Recording.EntityFrame(1, List.of(snap(1, 1, 0, 0, 0f))));
		r.frames.add(new Recording.EntityFrame(2, List.of(snap(1, 2, 0, 0, 0f), npc)));
		r.frames.add(new Recording.EntityFrame(3, List.of(snap(1, 3, 0, 0, 0f))));
		r.frames.add(new Recording.EntityFrame(4, List.of(snap(1, 4, 0, 0, 0f), npc4)));
		List<PlaybackTimeline.GhostPose> g = PlaybackTimeline.ghostsAt(r, 1);
		check(g.size() == 2, "npc stays at odd tick");
		near(find(g, 1).x(), 1, 1e-9, "player uses odd frame");
		near(find(g, 9).x(), 50, 1e-9, "npc holds between equal even frames");
		g = PlaybackTimeline.ghostsAt(r, 2.5);
		near(find(g, 1).x(), 2.5, 1e-9, "player interpolates odd/even");
		near(find(g, 9).x(), 51, 1e-9, "npc interpolates 2->4");
		g = PlaybackTimeline.ghostsAt(r, 3);
		check(find(g, 9) != null, "npc present at odd tick 3");
		near(find(g, 1).x(), 3, 1e-9, "player at 3");
		// 全実体フレームから消えた実体は、その偶数 tick で消える
		Recording q = clip(20);
		q.frames.add(new Recording.EntityFrame(0, List.of(snap(1, 0, 0, 0, 0f), npc)));
		q.frames.add(new Recording.EntityFrame(1, List.of(snap(1, 1, 0, 0, 0f))));
		q.frames.add(new Recording.EntityFrame(2, List.of(snap(1, 2, 0, 0, 0f))));
		check(find(PlaybackTimeline.ghostsAt(q, 1), 9) != null, "npc still there at odd tick before its last full frame ends");
		check(find(PlaybackTimeline.ghostsAt(q, 2), 9) == null, "npc gone at next full frame");
	}

	static void projection() {
		double[] c = PlaybackTimeline.project(0, 0, 0, 0, 0, 70, 0, 0, 10, 200, 100);
		check(c != null && Math.abs(c[0] - 100) < 1e-6 && Math.abs(c[1] - 50) < 1e-6, "ahead is screen center");
		double[] r = PlaybackTimeline.project(0, 0, 0, 0, 0, 70, -2, 0, 10, 200, 100);
		check(r != null && r[0] > 100, "-X is to the right at yaw 0");
		double[] u = PlaybackTimeline.project(0, 0, 0, 0, 0, 70, 0, 2, 10, 200, 100);
		check(u != null && u[1] < 50, "higher is up on screen");
		check(PlaybackTimeline.project(0, 0, 0, 0, 0, 70, 0, 0, -10, 200, 100) == null, "behind -> null");
		check(PlaybackTimeline.project(0, 0, 0, 0, 0, 70, 50, 0, 10, 200, 100) == null, "far off-screen -> null");
		double[] y = PlaybackTimeline.project(0, 0, 0, 90, 0, 70, -10, 0, 0, 200, 100);
		check(y != null && Math.abs(y[0] - 100) < 1e-6, "yaw 90 faces -X");
	}

	static void hideOwner() {
		List<PlaybackTimeline.GhostPose> l = new ArrayList<>();
		Recording.EntitySnap me = snap(1, 0, 64, 0, 0f);
		me = new Recording.EntitySnap(1, "minecraft:player", "me", "", 0, 64, 0, 0f, 0f, 0f, 0f, 0, "", -1);
		l.add(new PlaybackTimeline.GhostPose(1, me, 0, 64, 0, 0, 0, 0, 0));
		l.add(new PlaybackTimeline.GhostPose(2, snap(2, 0, 64, 0, 0f), 0, 64, 0, 0, 0, 0, 0));
		PlaybackTimeline.CameraPose first = new PlaybackTimeline.CameraPose(0.2, 65.6, 0, 0, 0, false, 70);
		check(PlaybackTimeline.hideOwnerNearCamera(l, "me", first, 1.0).size() == 1, "owner hidden in first person");
		PlaybackTimeline.CameraPose selfie = new PlaybackTimeline.CameraPose(0, 65.6, 2, 180, 0, true, 70);
		check(PlaybackTimeline.hideOwnerNearCamera(l, "me", selfie, 1.0).size() == 2, "owner kept in selfie/drone");
		check(PlaybackTimeline.hideOwnerNearCamera(l, "me", null, 1.0).size() == 2, "no camera keeps all");
	}

	static void lanes() {
		// 幅 100 のコメントを同時に 3 つ、3 段 -> 全部別の段
		int[] ticks = { 10, 10, 10 };
		int[] w = { 100, 100, 100 };
		int[] l = CommentLanes.assign(ticks, w, 3, 400, 100, 10);
		check(l[0] != l[1] && l[1] != l[2] && l[0] != l[2], "simultaneous comments use distinct lanes");
		// 速さ 4px/tick。幅100+間隔10 = 27.5 tick 後に空く
		int[] t2 = { 0, 20, 30 };
		int[] w2 = { 100, 100, 100 };
		int[] l2 = CommentLanes.assign(t2, w2, 1, 400, 100, 10);
		check(l2[0] == 0 && l2[1] == 0 && l2[2] == 0, "single lane always lane 0 (overlap allowed)");
		int[] l3 = CommentLanes.assign(t2, w2, 2, 400, 100, 10);
		check(l3[0] == 0, "first in lane 0");
		check(l3[1] == 1, "second (20 < 27.5) goes to lane 1");
		check(l3[2] == 0, "third (30 >= 27.5) back to lane 0");
		// 順不同入力
		int[] t4 = { 30, 0, 20 };
		int[] l4 = CommentLanes.assign(t4, w2, 2, 400, 100, 10);
		check(l4[1] == 0 && l4[2] == 1 && l4[0] == 0, "unsorted input handled");
		// 全段が埋まっていたら一番早く空く段へ
		int[] t5 = { 0, 1, 2 };
		int[] l5 = CommentLanes.assign(t5, w2, 2, 400, 100, 10);
		check(l5[0] == 0 && l5[1] == 1 && l5[2] == 0, "all busy -> earliest free lane");
		check(CommentLanes.assign(new int[0], new int[0], 3, 400, 100, 10).length == 0, "empty");
		near(CommentLanes.x(10, 10, 400, 100), 400, 1e-9, "starts at right edge");
		near(CommentLanes.x(10, 60, 400, 100), 200, 1e-9, "half way");
		near(CommentLanes.lifeTicks(100, 400, 100), 125, 1e-9, "life ticks");
	}
}
