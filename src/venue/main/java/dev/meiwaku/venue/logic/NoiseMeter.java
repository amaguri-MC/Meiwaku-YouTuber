package dev.meiwaku.venue.logic;

import java.util.EnumSet;
import java.util.Set;

/**
 * 騒がしさメーター（MC非依存）。値 0〜100。音・走る・ジャンプ・チャットで {@link #add}、時間で下がる。
 * 赤（RED 以上）が続くと SCOLD（シーッ）、さらに続くと CHASE（出ていきなさい）。最大になった瞬間 MAXED。
 */
public final class NoiseMeter {
	public enum Event { SCOLD, CHASE, MAXED }

	public static final double MAX = 100.0;
	public static final double RED = 60.0;          // ブロック状態 level 3 以上
	public static final double CALM = 30.0;
	public static final double DECAY_PER_TICK = 0.25; // 毎秒5
	public static final int SCOLD_DELAY = 10;       // 赤がこのtick続いたら SCOLD
	public static final int CHASE_DELAY = 100;      // SCOLD の後も赤のままこのtick続いたら CHASE
	public static final int CALM_RESET = 100;

	private double value;
	private int redTicks, sinceScold, calmTicks;
	private int stage;            // 0 平常 / 1 注意済み / 2 追い出し済み
	private boolean maxLatch;
	private boolean pendingMax;

	public double value() { return value; }

	/** ブロック状態用の段階 0〜4。 */
	public int level() { return (int) Math.min(4, Math.floor(value / 20.0)); }

	public int stage() { return stage; }

	public void add(double amount) {
		if (amount <= 0) return;
		value = Math.min(MAX, value + amount);
		if (value >= MAX && !maxLatch) { maxLatch = true; pendingMax = true; }
	}

	/** dt tick 進める。起きた出来事を返す。 */
	public Set<Event> tick(int dt) {
		Set<Event> ev = EnumSet.noneOf(Event.class);
		value = Math.max(0.0, value - DECAY_PER_TICK * dt);
		if (value < 50.0) maxLatch = false;
		if (pendingMax) { pendingMax = false; ev.add(Event.MAXED); if (stage == 0) { stage = 1; sinceScold = 0; ev.add(Event.SCOLD); } }
		if (value >= RED) { redTicks += dt; calmTicks = 0; } else { redTicks = Math.max(0, redTicks - dt); if (value < CALM) calmTicks += dt; }
		if (stage == 0 && redTicks >= SCOLD_DELAY) { stage = 1; sinceScold = 0; ev.add(Event.SCOLD); }
		else if (stage == 1) {
			sinceScold += dt;
			if (value >= RED && sinceScold >= CHASE_DELAY) { stage = 2; ev.add(Event.CHASE); }
		}
		if (stage > 0 && calmTicks >= CALM_RESET) { stage = 0; redTicks = 0; calmTicks = 0; }
		return ev;
	}

	/** 上映中の映画館用: 値が閾値を超えたらスタッフを呼ぶだけの簡易判定（SCOLD と同じ流れ）。 */
	public static boolean isRed(double v) { return v >= RED; }
}
