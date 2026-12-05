package dev.meiwaku.venue.service;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 体育館: 跳び箱を連続で飛ぶ・マットで大ジャンプで GYM_STUNT（5秒に1回まで）。体育の先生が拍手（LAUGH）か説教（SCOLD）。 */
public final class GymService {
	private static final int STUNT_COOLDOWN = 100;
	private static final int COMBO_WINDOW = 120;
	private static final Cooldown<UUID> STUNT_CD = new Cooldown<>(STUNT_COOLDOWN);
	private static final Cooldown<UUID> TRIP_CD = new Cooldown<>(40);
	private static final Map<UUID, Long> LAST_VAULT = new HashMap<>();

	/** 跳び箱を飛び越えた。直前（6秒以内）にも飛んでいれば連続技。 */
	public static void onVault(ServerLevel level, ServerPlayer p) {
		long now = level.getServer().getTickCount();
		Long last = LAST_VAULT.put(p.getUUID(), now);
		if (last != null && now - last <= COMBO_WINDOW) stunt(level, p, "跳び箱連続");
	}

	public static void onBigJump(ServerLevel level, ServerPlayer p) {
		stunt(level, p, "マット大ジャンプ");
	}

	public static boolean tryTrip(ServerLevel level, ServerPlayer p) {
		return TRIP_CD.tryUse(p.getUUID(), level.getServer().getTickCount());
	}

	private static void stunt(ServerLevel level, ServerPlayer p, String detail) {
		if (!STUNT_CD.tryUse(p.getUUID(), level.getServer().getTickCount())) return;
		Vec3 at = p.position();
		Fx.prank(level, PrankType.GYM_STUNT, at, p.getUUID(), null, 1.0F, detail);
		Reaction r = level.getRandom().nextBoolean() ? Reaction.LAUGH : Reaction.SCOLD;
		Fx.react(level, at, NpcRole.PE_TEACHER, 40.0, r, p);
	}

	public static void clear() { LAST_VAULT.clear(); STUNT_CD.clear(); TRIP_CD.clear(); }

	private GymService() {}
}
