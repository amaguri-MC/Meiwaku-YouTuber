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

	static String dimKey(ServerLevel level) {
		return level.dimension().identifier().toString();
	}
}
