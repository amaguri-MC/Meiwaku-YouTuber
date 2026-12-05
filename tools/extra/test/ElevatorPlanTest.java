import dev.meiwaku.extra.elevator.ElevatorPlan;
import dev.meiwaku.extra.logic.CustomerQuiz;
import java.util.List;

/** ElevatorPlan / CustomerQuiz の自己テスト（javac 単体）。 */
public class ElevatorPlanTest {
	static int fails;

	static void check(boolean ok, String msg) {
		if (!ok) { fails++; System.out.println("NG: " + msg); } else System.out.println("ok: " + msg);
	}

	public static void main(String[] args) {
		// --- 階のリスト
		int[] f = ElevatorPlan.floors(List.of(24, 4, 14, 4, 9));
		check(java.util.Arrays.equals(f, new int[] {4, 9, 14, 24}), "floors は昇順・重複なし");
		check(ElevatorPlan.indexOf(f, 14) == 2 && ElevatorPlan.indexOf(f, 5) == -1, "indexOf");
		check(ElevatorPlan.nextIndex(4, 0) == 1 && ElevatorPlan.nextIndex(4, 3) == 0, "nextIndex は最上階の次が最下階");

		// --- 全階押しの停止順
		check(ElevatorPlan.allFloorsStops(4, 0).equals(List.of(1, 2, 3)), "最下階から: 1,2,3");
		check(ElevatorPlan.allFloorsStops(4, 3).equals(List.of(2, 1, 0)), "最上階から: 2,1,0");
		check(ElevatorPlan.allFloorsStops(4, 1).equals(List.of(2, 3, 2, 1, 0)), "中間から: 上りで全部→下りで全部");
		check(ElevatorPlan.allFloorsStops(1, 0).isEmpty(), "1階だけなら空");
		check(ElevatorPlan.allFloorsStops(2, 0).equals(List.of(1)) && ElevatorPlan.allFloorsStops(2, 1).equals(List.of(0)), "2階");

		// --- 区間の時間
		check(ElevatorPlan.legTicks(0) == 0, "距離0は0tick");
		check(ElevatorPlan.legTicks(1) == ElevatorPlan.MIN_LEG_TICKS, "近距離は最小tick");
		check(ElevatorPlan.legTicks(5) == (int) Math.ceil(1.5 * 5 / ElevatorPlan.BASE_SPEED), "5ブロックは 1.5*d/速度");
		check(ElevatorPlan.legTicks(200) == ElevatorPlan.MAX_LEG_TICKS, "超長距離は最大tickで頭打ち");
		boolean mono = true;
		for (double dist : new double[] {5, 20, -5, -33.5}) {
			int total = ElevatorPlan.legTicks(dist);
			double prev = 0;
			double maxStep = 0;
			for (int t = 0; t <= total; t++) {
				double o = ElevatorPlan.legOffset(dist, total, t);
				if (Math.abs(o) + 1.0E-12 < Math.abs(prev) || (o != 0 && Math.signum(o) != Math.signum(dist))) { mono = false; System.out.println("  dist=" + dist + " t=" + t + " o=" + o + " prev=" + prev); }
				maxStep = Math.max(maxStep, Math.abs(o - prev));
				prev = o;
			}
			if (Math.abs(ElevatorPlan.legOffset(dist, total, total) - dist) > 1.0E-9) mono = false;
			if (Math.abs(ElevatorPlan.legOffset(dist, total, 0)) > 1.0E-9) mono = false;
		}
		check(mono, "legOffset は 0 から dist まで単調（符号も一致）");
		double step = 0;
		int total30 = ElevatorPlan.legTicks(30);
		for (int t = 1; t <= total30; t++) step = Math.max(step, ElevatorPlan.legOffset(30, total30, t) - ElevatorPlan.legOffset(30, total30, t - 1));
		check(step < 1.0, "30ブロックでも 1 tick の最大移動は 1 ブロック未満（" + step + "）");

		// --- 時間割: 4,9,14,24 の階を 9→全階押し
		int[] fl = f;
		int cur = 1;
		List<Integer> stops = ElevatorPlan.allFloorsStops(fl.length, cur);
		ElevatorPlan.Timeline tl = ElevatorPlan.build(fl, cur, stops, ElevatorPlan.DWELL_TICKS);
		check(tl.stops.size() == stops.size(), "停止数 = " + stops.size());
		boolean orderOk = true, timeOk = true;
		int prevDepart = 0;
		for (int i = 0; i < tl.stops.size(); i++) {
			ElevatorPlan.Stop s = tl.stops.get(i);
			if (s.floorIdx() != stops.get(i)) orderOk = false;
			if (s.arriveTick() < prevDepart || s.departTick() - s.arriveTick() != ElevatorPlan.DWELL_TICKS) timeOk = false;
			prevDepart = s.departTick();
		}
		check(orderOk, "停止順が全階押しのとおり");
		check(timeOk, "到着は前の出発以降・扉は DWELL tick 開く");
		check(Math.abs(tl.yAt(0) - fl[cur]) < 1.0E-9, "t=0 のかご位置は出発階");
		boolean arriveY = true;
		for (ElevatorPlan.Stop s : tl.stops) {
			if (Math.abs(tl.yAt(s.arriveTick()) - fl[s.floorIdx()]) > 1.0E-9) arriveY = false;
			if (Math.abs(tl.yAt(s.departTick() - 1) - fl[s.floorIdx()]) > 1.0E-9) arriveY = false;
			if (tl.stopAt(s.arriveTick()) == null || tl.moving(s.arriveTick())) arriveY = false;
		}
		check(arriveY, "各停止の到着〜扉が開いている間、かごはその階の y に止まる");
		check(tl.moving(1) && !tl.moving(tl.stops.get(0).arriveTick()), "走行中と停止中の判定");
		check(tl.done(tl.totalTicks()) && !tl.done(tl.totalTicks() - 1), "運行終了の判定");
		double maxJump = 0;
		for (int t = 1; t <= tl.totalTicks(); t++) maxJump = Math.max(maxJump, Math.abs(tl.yAt(t) - tl.yAt(t - 1)));
		check(maxJump < 1.0, "全運行を通して 1 tick の移動は 1 ブロック未満（最大 " + maxJump + "）");
		// 通過した y はすべて階の範囲内（行き過ぎない）
		boolean inRange = true;
		for (int t = 0; t <= tl.totalTicks(); t++) { double y = tl.yAt(t); if (y < fl[0] - 1.0E-9 || y > fl[fl.length - 1] + 1.0E-9) inRange = false; }
		check(inRange, "かごは最下階〜最上階の外に出ない");
		// 区間の出発・到着 y（床の開閉判定に使う）
		ElevatorPlan.Stop st0 = tl.stops.get(0);
		check(Math.abs(tl.legFromAt(1) - fl[cur]) < 1.0E-9 && Math.abs(tl.legToAt(1) - fl[stops.get(0)]) < 1.0E-9, "legFromAt/legToAt は最初の区間の出発階・到着階");
		int midTick = tl.stops.get(1).arriveTick() - 1;
		check(Math.abs(tl.legFromAt(midTick) - fl[stops.get(0)]) < 1.0E-9 && Math.abs(tl.legToAt(midTick) - fl[stops.get(1)]) < 1.0E-9, "2 つ目の区間（9→14 の途中）の出発・到着");
		// 全階押しの折り返し: 上りの最後の区間の次は下り
		int downTick = tl.stops.get(2).departTick() + 1;
		check(tl.legToAt(downTick) < tl.legFromAt(downTick), "最上階を過ぎたら下りの区間になる");
		// 1 区間だけ（次の階）
		ElevatorPlan.Timeline one = ElevatorPlan.build(fl, 3, List.of(ElevatorPlan.nextIndex(fl.length, 3)), ElevatorPlan.DWELL_TICKS);
		check(Math.abs(one.yAt(one.stops.get(0).arriveTick()) - fl[0]) < 1.0E-9 && one.stops.get(0).arriveTick() == ElevatorPlan.MAX_LEG_TICKS * 0 + ElevatorPlan.legTicks(-20), "最上階の次は最下階（20 ブロック下り）");

		// --- 客の質問
		check(CustomerQuiz.QUESTIONS.size() == 10, "質問は10種");
		boolean quizOk = true;
		for (CustomerQuiz.Question q : CustomerQuiz.QUESTIONS) {
			if (q.options().size() != 3) quizOk = false;
			java.util.Set<CustomerQuiz.Outcome> seen = java.util.EnumSet.noneOf(CustomerQuiz.Outcome.class);
			for (CustomerQuiz.Option o : q.options()) seen.add(o.outcome());
			if (seen.size() != 3) quizOk = false;
		}
		check(quizOk, "各質問に選択肢3つ（感謝・困惑・怒りが1つずつ）");
		check(CustomerQuiz.pick(new java.util.Random(1)) != null, "pick");
		System.out.println(fails == 0 ? "ALL OK" : ("FAILED: " + fails));
		if (fails != 0) System.exit(1);
	}
}
