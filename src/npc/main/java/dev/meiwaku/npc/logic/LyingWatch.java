package dev.meiwaku.npc.logic;

/**
 * 倒れた・挟まった NPC の見張り（MC 非依存）。毎 tick 呼ぶ。
 * 横たわり/壁の中が連続10秒で起き上がらせ、それでも30秒続いたら VANISH（消して補充）。
 * その場から1.5ブロック以上動いたら数え直し。起き上がって5秒普通にしていれば解除。
 */
public final class LyingWatch {
	public enum Action { NONE, STAND_UP, VANISH }

	public static final int STAND_UP_TICKS = 10 * 20;
	public static final int VANISH_TICKS = 30 * 20;
	public static final int RECOVER_TICKS = 5 * 20;

	private int lying;
	private int notLying;

	/** @param isLying 倒れている/壁の中 @param moved 見張り開始の位置から離れた */
	public Action tick(boolean isLying, boolean moved) {
		if (moved) {
			lying = isLying ? 1 : 0;
			notLying = 0;
			return Action.NONE;
		}
		if (isLying) {
			lying++;
			notLying = 0;
		} else if (++notLying >= RECOVER_TICKS) {
			lying = 0;
		}
		if (lying >= VANISH_TICKS) {
			lying = 0;
			return Action.VANISH;
		}
		if (isLying && lying >= STAND_UP_TICKS && lying % 20 == 0) return Action.STAND_UP;
		return Action.NONE;
	}

	public int lyingTicks() { return lying; }
}
