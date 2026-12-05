package dev.meiwaku.extra.elevator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * エレベーターの移動計算（MC 非依存の純 Java。javac 単体でテストする）。
 * 階 = 操作盤が置かれた y 座標（足元の高さ）。階の番号（index）は低い方から 0,1,2…。
 */
public final class ElevatorPlan {
	/** 通常の最高速度（ブロック/tick）。 */
	public static final double BASE_SPEED = 0.45;
	/** 1 区間の最大 tick。プレイヤーが空中に居続けてキックされないよう、長距離は速くして収める（バニラは約 80 tick で飛行キック）。 */
	public static final int MAX_LEG_TICKS = 60;
	public static final int MIN_LEG_TICKS = 16;
	/** 到着して扉が開いている時間。 */
	public static final int DWELL_TICKS = 36;

	/** 階の y 座標リスト → 昇順・重複なしの配列。 */
	public static int[] floors(Collection<Integer> ys) {
		return new TreeSet<>(ys).stream().mapToInt(Integer::intValue).toArray();
	}

	/** y に一致する階の index。無ければ -1。 */
	public static int indexOf(int[] floors, int y) {
		for (int i = 0; i < floors.length; i++) if (floors[i] == y) return i;
		return -1;
	}

	/** 次の階（上へ。最上階の次は最下階に戻る）。 */
	public static int nextIndex(int count, int cur) {
		if (count <= 0) return 0;
		return (cur + 1) % count;
	}

	/**
	 * 「全階押し」の停止順。今いる階の上の階を順に最上階まで全部止まり、そのまま下へ最下階まで全部止まる。
	 * 最下階にいれば上りだけ、最上階にいれば下りだけ。
	 */
	public static List<Integer> allFloorsStops(int count, int cur) {
		List<Integer> out = new ArrayList<>();
		if (count < 2) return out;
		for (int i = cur + 1; i < count; i++) out.add(i);
		if (cur > 0) {
			for (int i = count - 2; i >= 0; i--) out.add(i);
		}
		return out;
	}

	/** 距離 dist（ブロック）を走る区間の tick 数（BASE_SPEED で走り、長距離は MAX_LEG_TICKS に収める）。0 距離は 0。 */
	public static int legTicks(double dist) {
		double d = Math.abs(dist);
		if (d < 1.0E-9) return 0;
		int t = (int) Math.ceil(1.5 * d / BASE_SPEED);
		return Math.max(MIN_LEG_TICKS, Math.min(MAX_LEG_TICKS, t));
	}

	/** 区間の開始から tick 経過したときの移動量（0〜dist、smoothstep で滑らかに加減速。単調増加）。 */
	public static double legOffset(double dist, int total, int tick) {
		if (total <= 0) return dist;
		if (tick <= 0) return 0.0;
		if (tick >= total) return dist;
		double u = (double) tick / total;
		return dist * (u * u * (3.0 - 2.0 * u));
	}

	/** 停止 1 回分。floorIdx の階に arriveTick に着き、departTick に出発する（最後の停止の departTick = 終了）。 */
	public record Stop(int floorIdx, int arriveTick, int departTick) {}

	/** 1 回の運行（出発階から stops を順に巡る）の時間割。tick は運行開始からの経過。 */
	public static final class Timeline {
		public final int[] floors;
		public final int startIdx;
		public final List<Stop> stops;
		private final int[] legStart;   // 各区間の出発 tick
		private final int[] legTotal;   // 各区間の所要 tick
		private final double[] legFrom; // 各区間の出発 y
		private final double[] legDist; // 各区間の移動量（符号つき）

		Timeline(int[] floors, int startIdx, List<Stop> stops, int[] legStart, int[] legTotal, double[] legFrom, double[] legDist) {
			this.floors = floors; this.startIdx = startIdx; this.stops = stops;
			this.legStart = legStart; this.legTotal = legTotal; this.legFrom = legFrom; this.legDist = legDist;
		}

		public int totalTicks() { return stops.isEmpty() ? 0 : stops.get(stops.size() - 1).departTick(); }

		/** tick におけるかごの y。 */
		public double yAt(int tick) {
			if (stops.isEmpty()) return floors[startIdx];
			for (int i = 0; i < legStart.length; i++) {
				int end = legStart[i] + legTotal[i];
				if (tick < end) return legFrom[i] + legOffset(legDist[i], legTotal[i], tick - legStart[i]);
				if (tick < stops.get(i).departTick() || i == legStart.length - 1) return legFrom[i] + legDist[i];
			}
			return floors[stops.get(stops.size() - 1).floorIdx()];
		}

		/** 走行中の区間の出発 y（走行中でなければ、その時点のかご位置）。 */
		public double legFromAt(int tick) {
			for (int i = 0; i < legStart.length; i++) {
				if (tick >= legStart[i] && tick < legStart[i] + legTotal[i]) return legFrom[i];
			}
			return yAt(tick);
		}

		/** 走行中の区間の到着 y（走行中でなければ、その時点のかご位置）。 */
		public double legToAt(int tick) {
			for (int i = 0; i < legStart.length; i++) {
				if (tick >= legStart[i] && tick < legStart[i] + legTotal[i]) return legFrom[i] + legDist[i];
			}
			return yAt(tick);
		}

		/** tick に止まっている（扉が開いている）なら停止、走行中なら null。 */
		public Stop stopAt(int tick) {
			for (Stop s : stops) if (tick >= s.arriveTick() && tick < s.departTick()) return s;
			return null;
		}

		public boolean moving(int tick) { return tick < totalTicks() && stopAt(tick) == null; }
		public boolean done(int tick) { return tick >= totalTicks(); }
	}

	/** startIdx から stopIdx を順に巡る時間割を作る。同じ階が連続する場合は走行 0 tick（その場で扉だけ）。 */
	public static Timeline build(int[] floors, int startIdx, List<Integer> stopIdx, int dwell) {
		int n = stopIdx.size();
		int[] ls = new int[n], lt = new int[n];
		double[] lf = new double[n], ld = new double[n];
		List<Stop> stops = new ArrayList<>();
		int t = 0;
		int cur = startIdx;
		for (int i = 0; i < n; i++) {
			int to = stopIdx.get(i);
			double from = floors[cur], dist = floors[to] - floors[cur];
			int total = legTicks(dist);
			ls[i] = t; lt[i] = total; lf[i] = from; ld[i] = dist;
			int arrive = t + total;
			int depart = arrive + dwell;
			stops.add(new Stop(to, arrive, depart));
			t = depart;
			cur = to;
		}
		return new Timeline(floors, startIdx, List.copyOf(stops), ls, lt, lf, ld);
	}

	private ElevatorPlan() {}
}
