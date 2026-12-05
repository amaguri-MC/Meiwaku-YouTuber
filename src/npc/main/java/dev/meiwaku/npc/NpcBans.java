package dev.meiwaku.npc;

import dev.meiwaku.core.api.MapApi;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * 出禁。警備員に捕まったプレイヤーは、そのマップに30秒入れない（警備員が見つけ次第追う）。
 * サーバースレッド専用。期限は level.getGameTime() で持つ（保存しない）。
 */
public final class NpcBans {
	public static final int BAN_TICKS = 30 * 20;
	private static final Map<String, Long> BANS = new HashMap<>();

	/** マップの識別子。MapApi があればマップ名、無ければ 128 ブロック格子の区画名。 */
	public static String areaKey(ServerLevel level, BlockPos pos) {
		MapApi api = MapApi.get();
		if (api != null) {
			Optional<String> m = api.mapAt(level, pos);
			if (m.isPresent()) return level.dimension().identifier() + "/" + m.get();
		}
		return level.dimension().identifier() + "/area_" + Math.floorDiv(pos.getX(), 128) + "_" + Math.floorDiv(pos.getZ(), 128);
	}

	public static void ban(ServerLevel level, UUID player, String areaKey) {
		if (isBanned(level, player, areaKey)) return; // 出禁中に再確保されても延長しない（無限ループ防止）
		BANS.put(player + "@" + areaKey, level.getGameTime() + BAN_TICKS);
	}

	public static boolean isBanned(ServerLevel level, UUID player, String areaKey) {
		String k = player + "@" + areaKey;
		Long until = BANS.get(k);
		if (until == null) return false;
		if (level.getGameTime() >= until) { BANS.remove(k); return false; }
		return true;
	}

	/** そのプレイヤーの出禁を全部解除（買収）。 */
	public static void clearAll(UUID player) {
		String prefix = player + "@";
		BANS.keySet().removeIf(k -> k.startsWith(prefix));
	}

	/** 出禁の残り tick（無ければ 0）。 */
	public static long remaining(ServerLevel level, UUID player, String areaKey) {
		Long until = BANS.get(player + "@" + areaKey);
		return until == null ? 0 : Math.max(0, until - level.getGameTime());
	}

	private NpcBans() {}
}
