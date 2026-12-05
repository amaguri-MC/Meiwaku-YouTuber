package dev.meiwaku.npc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** 良いこと（ゴミ拾い・人助け・片付け）をした直後30秒は、警備員・店員は追跡をやめる。サーバースレッド専用・保存しない。 */
public final class NpcGoodDeeds {
	public static final int TICKS = 30 * 20;
	private static final Map<UUID, Long> UNTIL = new HashMap<>();

	public static void grant(ServerLevel level, UUID player) {
		UNTIL.put(player, level.getGameTime() + TICKS);
	}

	public static boolean isActive(ServerLevel level, UUID player) {
		Long u = UNTIL.get(player);
		if (u == null) return false;
		if (level.getGameTime() >= u) { UNTIL.remove(player); return false; }
		return true;
	}

	private NpcGoodDeeds() {}
}
