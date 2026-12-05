package dev.meiwaku.maps;

import dev.meiwaku.core.api.MapApi;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** npc 担当（警備員のつまみ出し）が呼ぶ MapApi の実装。建てたマップの範囲を SavedData から引く。 */
final class MapApiImpl implements MapApi {
	@Override
	public Optional<String> mapAt(ServerLevel level, BlockPos pos) {
		MapStore.Entry e = MapStore.get(level.getServer()).at(dimKey(level), pos);
		return e == null ? Optional.empty() : Optional.of(e.name());
	}

	@Override
	public Optional<Vec3> exitPoint(ServerLevel level, BlockPos pos) {
		MapStore.Entry e = MapStore.get(level.getServer()).at(dimKey(level), pos);
		return e == null ? Optional.empty() : Optional.of(new Vec3(e.exitX(), e.exitY(), e.exitZ()));
	}

	/** home の spawn を最優先、無ければ road の出口、無ければ最後に建てたマップの出口。 */
	@Override
	public Optional<Vec3> startPoint(ServerLevel level) {
		String dim = dimKey(level);
		MapStore.Entry home = null, road = null, last = null;
		for (MapStore.Entry e : MapStore.get(level.getServer()).all()) {
			if (!e.dim().equals(dim)) continue;
			last = e;
			if (e.name().equals("home")) home = e;
			if (e.name().equals("road")) road = e;
		}
		if (home != null) {
			return Optional.of(home.hasSpawn() ? new Vec3(home.spawnX(), home.spawnY(), home.spawnZ()) : new Vec3(home.exitX(), home.exitY(), home.exitZ()));
		}
		MapStore.Entry pick = road != null ? road : last;
		return pick == null ? Optional.empty() : Optional.of(new Vec3(pick.exitX(), pick.exitY(), pick.exitZ()));
	}

	static String dimKey(ServerLevel level) {
		return level.dimension().identifier().toString();
	}
}
