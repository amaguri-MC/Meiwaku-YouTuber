package dev.meiwaku.extra.service;

import dev.meiwaku.core.api.MapApi;
import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.NpcRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 近くの NPC を探す共通ヘルパー（MeiwakuNpc を実装した実体）。 */
public final class Npcs {
	/** 半径 range 以内の NPC 実体（役で絞り込み可）。 */
	public static List<Entity> near(ServerLevel level, Vec3 center, double range, Predicate<MeiwakuNpc> filter) {
		AABB box = new AABB(center, center).inflate(range);
		double r2 = range * range;
		List<Entity> out = new ArrayList<>();
		for (Entity e : level.getEntities((Entity) null, box, x -> x instanceof MeiwakuNpc && x.isAlive())) {
			if (e.position().distanceToSqr(center) > r2) continue;
			if (filter == null || filter.test((MeiwakuNpc) e)) out.add(e);
		}
		return out;
	}

	public static boolean isStaff(NpcRole role) {
		return role == NpcRole.CLERK || role == NpcRole.SECURITY || role == NpcRole.FURNITURE_STAFF;
	}

	/** pos のあるマップ名（マップ外・MapApi 未登録なら empty）。 */
	public static Optional<String> mapAt(ServerLevel level, BlockPos pos) {
		MapApi api = MapApi.get();
		if (api == null) return Optional.empty();
		return api.mapAt(level, pos);
	}

	/** a と b が同じマップの中か。a がマップ外なら半径 fallback ブロック以内。 */
	public static boolean sameArea(ServerLevel level, BlockPos origin, Optional<String> originMap, Vec3 other, double fallback) {
		if (originMap.isPresent()) {
			return mapAt(level, BlockPos.containing(other)).equals(originMap);
		}
		return other.distanceToSqr(Vec3.atCenterOf(origin)) <= fallback * fallback;
	}

	private Npcs() {}
}
