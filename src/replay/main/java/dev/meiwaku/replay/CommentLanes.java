package dev.meiwaku.replay;

import java.util.Arrays;

/**
 * ニコニコ風に流れるコメントの段（レーン）割り当て（MC非依存の純 Java）。
 * 全コメントは同じ速さで右端から左端へ流れる（画面幅を crossTicks で横切る）。
 * 前のコメントの末尾が右端から完全に出るまで、同じ段には次を出さない（同じ速さなので後から追いつかれない）。
 */
public final class CommentLanes {
	/**
	 * @param ticks     各コメントの出現 tick（順不同でよい）
	 * @param widths    各コメントの幅（px）
	 * @param laneCount 段数（1 以上）
	 * @param screenW   画面幅（px）
	 * @param crossTicks 画面幅を横切る時間（tick）
	 * @param gap       同じ段の前のコメントとの最小間隔（px）
	 * @return 各コメントの段番号（0 始まり）。空きが無ければ一番早く空く段に重ねる（落とさない）
	 */
	public static int[] assign(int[] ticks, int[] widths, int laneCount, int screenW, int crossTicks, int gap) {
		int n = ticks.length;
		int[] lane = new int[n];
		if (n == 0) return lane;
		laneCount = Math.max(1, laneCount);
		double v = (double) screenW / Math.max(1, crossTicks); // px / tick
		Integer[] order = new Integer[n];
		for (int i = 0; i < n; i++) order[i] = i;
		Arrays.sort(order, (a, b) -> ticks[a] != ticks[b] ? Integer.compare(ticks[a], ticks[b]) : Integer.compare(a, b));
		double[] freeAt = new double[laneCount];
		Arrays.fill(freeAt, Double.NEGATIVE_INFINITY);
		for (int idx : order) {
			int best = -1;
			for (int l = 0; l < laneCount; l++) {
				if (freeAt[l] <= ticks[idx]) { best = l; break; }
			}
			if (best < 0) {
				best = 0;
				for (int l = 1; l < laneCount; l++) if (freeAt[l] < freeAt[best]) best = l;
			}
			lane[idx] = best;
			freeAt[best] = ticks[idx] + (widths[idx] + gap) / v;
		}
		return lane;
	}

	/** コメントの現在の左端 x（px）。まだ出ていなければ screenW 以上、流れ切っていれば -width 未満。 */
	public static double x(int commentTick, double now, int screenW, int crossTicks) {
		double v = (double) screenW / Math.max(1, crossTicks);
		return screenW - v * (now - commentTick);
	}

	/** コメントが画面に居る間（出現から消えるまで）の tick 数。 */
	public static double lifeTicks(int width, int screenW, int crossTicks) {
		double v = (double) screenW / Math.max(1, crossTicks);
		return (screenW + width) / v;
	}

	private CommentLanes() {}
}
