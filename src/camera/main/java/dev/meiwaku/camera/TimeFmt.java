package dev.meiwaku.camera;

/** 時間の表示（MC 非依存）。 */
public final class TimeFmt {
	/** tick（20=1秒）を m:ss に。負は 0 扱い。 */
	public static String mmss(int ticks) {
		int s = Math.max(0, ticks) / 20;
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	private TimeFmt() {}
}
