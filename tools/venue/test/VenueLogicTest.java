import dev.meiwaku.venue.logic.*;
import java.util.*;

public class VenueLogicTest {
	static int fails = 0;
	static void check(boolean ok, String msg) { if (!ok) { fails++; System.out.println("NG  " + msg); } else System.out.println("OK  " + msg); }

	public static void main(String[] a) {
		// ---- 走路: 16 個のマーカー (x=2+5i, z=10)
		List<double[]> pts = new ArrayList<>(); List<Integer> ids = new ArrayList<>();
		for (int i = 0; i < 16; i++) { pts.add(new double[] {2 + i * 5 + 0.5, 1, 10.5}); ids.add(i); }
		TrainPath p = new TrainPath(pts, ids);
		check(Math.abs(p.length() - 75) < 1e-9, "path length 75");
		check(Math.abs(p.stopS() - 37.5) < 1e-9, "stop = index 7.5 の位置 (7番と8番の間)");
		check(p.axis() == 0, "axis x");
		check(Math.abs(p.at(-10)[0] - (2.5 - 10)) < 1e-9, "extension before start");
		TrainPath q = TrainPath.decode(p.encode());
		check(q != null && Math.abs(q.length() - 75) < 1e-9, "encode/decode");

		// ---- 運行
		TrainSchedule ts = new TrainSchedule(p.length(), p.stopS(), 36, 0.9, 0.02);
		TrainSchedule.State s0 = ts.at(0);
		check(s0.phase() == TrainSchedule.Phase.DOORS_OPENING && Math.abs(s0.s() - 37.5) < 1e-9 && s0.speed() == 0, "t=0 停車しドアが開き始める");
		check(ts.at(DW(15)).door() > 0.4 && ts.at(DW(15)).door() < 0.6, "ドアは30tickで開く");
		check(ts.at(100).door() == 1.0 && ts.at(100).dwellTick() == TrainSchedule.MELODY_AT, "t=100 全開・発車メロディの tick");
		check(ts.at(199).door() < 0.05, "10秒後にドアが閉まる");
		TrainSchedule.State dep = ts.at(260);
		check(dep.phase() == TrainSchedule.Phase.DEPART && dep.speed() > 0 && dep.s() > 37.5, "10秒+ で発車・進行方向 +");
		check(!ts.at(200 + 400).visible() || ts.at(600).phase() != TrainSchedule.Phase.DWELL, "しばらくして走り去る");
		// 停車は 800 tick ごと（停止から30秒後に次の停止）
		TrainSchedule.State k1 = ts.at(800);
		check(k1.run() == 1 && k1.dir() == -1 && Math.abs(k1.s() - 37.5) < 1e-9 && k1.speed() == 0, "30秒後の次の停車は反対向き（往復）");
		// 速度は連続で、減速して止まる
		double prevS = Double.NaN; boolean mono = true; double maxV = 0, maxJump = 0;
		for (long t = 800 - ts.arrivalTicks(); t <= 800; t++) {
			TrainSchedule.State s = ts.at(t);
			if (!s.visible()) continue;
			if (!Double.isNaN(prevS)) { double dd = prevS - s.s(); if (dd < -1e-9) mono = false; maxJump = Math.max(maxJump, Math.abs(dd)); }
			prevS = s.s(); maxV = Math.max(maxV, Math.abs(s.speed()));
		}
		check(mono, "到着は逆向きに単調に進む");
		check(maxJump <= 0.9 + 1e-6, "1tick の移動は巡航速度以下 (" + maxJump + ")");
		check(Math.abs(ts.at(800 - 1).s() - 37.5) < 1.0, "停止の直前は停止点のすぐ手前");
		// 周期性・不可視区間
		int invisible = 0; for (long t = 0; t < 800; t++) if (!ts.at(t).visible()) invisible++;
		check(invisible > 100, "走り去って不在の区間がある (" + invisible + " tick)");
		// 長い時間でも同じ周期
		check(Math.abs(ts.at(8000).s() - 37.5) < 1e-9 && ts.at(8000).run() == 10 && ts.at(8000).dir() == 1, "t=8000 は run 10 の停車");
		// 負の時刻でも落ちない
		check(ts.at(-5).s() == ts.at(-5).s(), "t<0 でも計算できる");

		// ---- 騒がしさメーター
		NoiseMeter m = new NoiseMeter();
		check(m.level() == 0, "noise: 初期 level 0");
		m.add(45); check(m.level() == 2, "noise: 45 → level 2");
		Set<NoiseMeter.Event> ev = m.tick(1);
		check(ev.isEmpty() && m.value() < 45, "noise: 時間で下がる");
		m = new NoiseMeter(); m.add(70);
		boolean scold = false; for (int i = 0; i < 12; i++) { m.add(0.3); if (m.tick(1).contains(NoiseMeter.Event.SCOLD)) scold = true; }
		check(scold, "noise: 赤が続くと SCOLD");
		boolean chase = false; for (int i = 0; i < 130; i++) { m.add(0.3); if (m.tick(1).contains(NoiseMeter.Event.CHASE)) chase = true; }
		check(chase, "noise: さらに続くと CHASE");
		m = new NoiseMeter(); m.add(60); int maxed = 0; m.add(60); for (int i = 0; i < 3; i++) if (m.tick(1).contains(NoiseMeter.Event.MAXED)) maxed++;
		check(maxed == 1 && m.level() >= 4 - 1, "noise: 最大の瞬間に1回だけ MAXED");
		m = new NoiseMeter(); m.add(100); m.tick(1); for (int i = 0; i < 400; i++) m.tick(1); m.add(100);
		check(m.tick(1).contains(NoiseMeter.Event.MAXED), "noise: 静まれば再び MAXED");
		m = new NoiseMeter(); m.add(65); boolean sc = false; for (int i = 0; i < 20; i++) { m.add(0.3); if (m.tick(1).contains(NoiseMeter.Event.SCOLD)) sc = true; }
		for (int i = 0; i < 400; i++) m.tick(1);
		check(m.stage() == 0 && sc, "noise: 静かになれば平常に戻る");

		// ---- 連打
		SpamTracker t = new SpamTracker(40);
		check(t.hit(0) == 1 && t.hit(30) == 2 && t.hit(60) == 3 && t.hit(90) == 4 && t.hit(120) == 5, "spam: 2秒以内の連打は数え続ける");
		check(t.hit(200) == 1, "spam: 間が空けば数え直し");
		Cooldown<String> c = new Cooldown<>(100);
		check(c.tryUse("a", 0) && !c.tryUse("a", 50) && c.tryUse("a", 100) && c.tryUse("b", 10), "cooldown");

		// ---- パンチ
		int weak = PunchScore.score(0.2, false, 0, 1, 0), strong = PunchScore.score(1.0, true, 5, 8, 0);
		check(weak < PunchScore.HOUSE_RECORD + 100 && strong > weak + 800, "punch: 走り攻撃・落下・武器でボーナス (" + weak + " < " + strong + ")");

		System.out.println(fails == 0 ? "ALL PASS" : "FAILED " + fails);
		System.exit(fails == 0 ? 0 : 1);
	}
	static long DW(int t) { return t; }
}
