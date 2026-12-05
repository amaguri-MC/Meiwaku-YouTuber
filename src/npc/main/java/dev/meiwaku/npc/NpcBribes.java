package dev.meiwaku.npc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** 警備員への「差し入れ」で、そのプレイヤーを60秒見逃す。サーバースレッド専用・保存しない。 */
public final class NpcBribes {
	public static final int TICKS = 60 * 20;
	private static final Map<UUID, Long> UNTIL = new HashMap<>();

	public static void grant(ServerLevel level, UUID player) {
		UNTIL.put(player, level.getGameTime() + TICKS);
	}

	public static boolean isBribed(ServerLevel level, UUID player) {
		Long u = UNTIL.get(player);
		if (u == null) return false;
		if (level.getGameTime() >= u) { UNTIL.remove(player); return false; }
		return true;
	}

	private NpcBribes() {}
}
