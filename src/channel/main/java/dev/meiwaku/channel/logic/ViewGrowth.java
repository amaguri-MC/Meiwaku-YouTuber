package dev.meiwaku.channel.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * 再生数の伸び方（MC非依存）。アップ直後 0 回 → 約 6 分（サーバー tick で 7200）かけて最終値へ。
 * 最初は速く、後でゆっくり: f(t) = (1 - e^(-K t)) / (1 - e^(-K))。
 */
public final class ViewGrowth {
	/** 最終値に届くまでの tick（6 分）。 */
	public static final int GROW_TICKS = 7200;
	private static final double K = 4.0;
	private static final double NORM = 1.0 - Math.exp(-K);

	/** 再生数の節目（突破テロップ）。 */
	public static final long[] VIEW_MILESTONES = {
		100, 500, 1_000, 5_000, 10_000, 50_000, 100_000, 500_000, 1_000_000, 5_000_000, 10_000_000
	};
	/** 登録者数の節目。 */
	public static final long[] SUB_MILESTONES = {10, 50, 100, 500, 1_000, 5_000, 10_000, 50_000, 100_000, 1_000_000};

	/** 経過 tick → 最終値に対する割合 0..1。 */
	public static double fraction(int ageTicks) {
		if (ageTicks <= 0) return 0.0;
		if (ageTicks >= GROW_TICKS) return 1.0;
		double t = ageTicks / (double) GROW_TICKS;
		return (1.0 - Math.exp(-K * t)) / NORM;
	}

	/** 割合 u(0..1) に達する経過 tick（fraction の逆関数）。コメントの出現時刻に使う。 */
	public static int inverse(double u) {
		if (u <= 0) return 0;
		if (u >= 1) return GROW_TICKS;
		double t = -Math.log(1.0 - u * NORM) / K;
		return (int) Math.round(t * GROW_TICKS);
	}

	public static long viewsAt(long finalViews, int ageTicks) {
		return Math.round(finalViews * fraction(ageTicks));
	}

	public static boolean growing(int ageTicks) { return ageTicks < GROW_TICKS; }

	/** before → after の間に越えた節目（小さい順）。 */
	public static List<Long> crossed(long[] table, long before, long after) {
		List<Long> out = new ArrayList<>();
		for (long m : table) if (before < m && after >= m) out.add(m);
		return out;
	}

	/** 3 桁区切り。 */
	public static String comma(long n) {
		return String.format(java.util.Locale.ROOT, "%,d", n);
	}

	/** 「1,000回再生突破！」 */
	public static String milestoneText(long n) { return comma(n) + "回再生突破！"; }

	/** 急上昇に載せるか（伸びの途中で 1 回だけ）。 */
	public static boolean trendingReached(long finalViews, boolean buzz, int ageTicks) {
		double f = fraction(ageTicks);
		if (buzz && finalViews >= 1000) return f >= 0.15;
		return finalViews >= 5000 && f >= 0.40;
	}

	private ViewGrowth() {}
}
