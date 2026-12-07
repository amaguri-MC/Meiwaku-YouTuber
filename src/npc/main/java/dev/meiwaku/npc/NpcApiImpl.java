package dev.meiwaku.npc;

import dev.meiwaku.core.api.NpcApi;
import dev.meiwaku.core.npc.NpcRole;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;

/** maps 担当などが呼ぶ入口。役と見た目はランダム（役は呼び側が指定）。 */
final class NpcApiImpl implements NpcApi {
	@Override
	public Entity spawnNpc(ServerLevel level, BlockPos pos, NpcRole role, int homeRadius) {
		NpcEntity npc = NpcTypes.NPC.create(level, EntitySpawnReason.TRIGGERED);
		if (npc == null) return null;
		if (role == NpcRole.SECURITY && NpcWorld.guardIn(level, pos, null) != null) role = NpcRole.SHOPPER; // 警備員は1施設1人まで
		npc.setRole(role); // 見た目の枚数は役で決まるので、役を先に
		npc.setLook(ThreadLocalRandom.current().nextInt(64));
		npc.setHome(pos, homeRadius);
		npc.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, ThreadLocalRandom.current().nextFloat() * 360.0F, 0.0F);
		if (!level.addFreshEntity(npc)) return null;
		return npc;
	}

	@Override
	public Entity spawnCar(ServerLevel level, List<BlockPos> lane, int colorIndex) {
		if (lane == null || lane.isEmpty()) return null;
		CarEntity car = NpcTypes.CAR.create(level, EntitySpawnReason.TRIGGERED);
		if (car == null) return null;
		car.setColorIndex(colorIndex);
		car.setLane(lane);
		BlockPos p0 = lane.get(0);
		float yaw = 0.0F;
		if (lane.size() > 1) {
			BlockPos p1 = lane.get(1);
			yaw = (float) (Math.atan2(-(p1.getX() - p0.getX()), p1.getZ() - p0.getZ()) * (180.0 / Math.PI));
		}
		car.snapTo(p0.getX() + 0.5, p0.getY(), p0.getZ() + 0.5, yaw, 0.0F);
		car.yBodyRot = yaw;
		car.yHeadRot = yaw;
		if (!level.addFreshEntity(car)) return null;
		return car;
	}
}
