package dev.meiwaku.venue.logic;

/** 「連続で n 回」を数える（MC非依存）。前の操作から window tick 以内なら連続、超えたら数え直し。 */
public final class SpamTracker {
	private final int window;
	private long last = Long.MIN_VALUE / 2;
	private int streak;

	public SpamTracker(int windowTicks) { this.window = windowTicks; }

	/** 今の操作を数えて、連続回数（1 から）を返す。 */
	public int hit(long now) {
		if (now - last > window) streak = 0;
		last = now;
		return ++streak;
	}

	public int streak() { return streak; }

	public void reset() { streak = 0; }
}
