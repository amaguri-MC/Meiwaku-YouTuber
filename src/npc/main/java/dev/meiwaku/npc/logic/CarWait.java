package dev.meiwaku.npc.logic;

/**
 * 車の「前で待つ」時間の管理（MC 非依存）。毎 tick 呼ぶ。
 * NPC が前にいて10秒止まったら避けてもらう（ASK_NPC_MOVE を100tickごと）。20秒でも動かなければ、その NPC は無視して走り出す（IGNORE）。
 * 前の車は10秒待っても動かなければ無視して走り出す（車同士は当たらないので、待ちの輪っかが起きても必ず解ける）。
 * プレイヤーの前では待ち続ける（はねない）。
 */
public final class CarWait {
	public enum Kind { PLAYER, NPC, CAR }
	public enum Action { NONE, ASK_NPC_MOVE, IGNORE }

	public static final int ASK_TICKS = 10 * 20;
	public static final int GIVE_UP_NPC_TICKS = 20 * 20;
	public static final int GIVE_UP_CAR_TICKS = 10 * 20;

	private Object key;
	private int waited;

	public Action tick(Object obstacle, Kind kind, boolean stopped) {
		if (obstacle == null || !stopped) {
			key = null;
			waited = 0;
			return Action.NONE;
		}
		if (!obstacle.equals(key)) {
			key = obstacle;
			waited = 0;
		}
		waited++;
		switch (kind) {
			case CAR:
				if (waited >= GIVE_UP_CAR_TICKS) { waited = 0; return Action.IGNORE; }
				return Action.NONE;
			case NPC:
				if (waited >= GIVE_UP_NPC_TICKS) { waited = 0; return Action.IGNORE; }
				if (waited >= ASK_TICKS && waited % 100 == 0) return Action.ASK_NPC_MOVE;
				return Action.NONE;
			default:
				return Action.NONE;
		}
	}

	public int waited() { return waited; }
}
