package dev.meiwaku.core.api;

import dev.meiwaku.core.npc.NpcRole;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** npc 担当が実装して {@link #set} する。maps 担当が呼ぶ。 */
public interface NpcApi {
	/** NPC を出す。home を中心に homeRadius ブロック以内で暮らす。失敗したら null。 */
	Entity spawnNpc(ServerLevel level, BlockPos pos, NpcRole role, int homeRadius);

	/** 道路を走る車を出す。lane は順に巡回する地点（最後→最初に戻る）。失敗したら null。 */
	Entity spawnCar(ServerLevel level, java.util.List<BlockPos> lane, int colorIndex);

	Holder HOLDER = new Holder();

	static NpcApi get() { return HOLDER.value; }
	static void set(NpcApi api) { HOLDER.value = api; }

	final class Holder { private NpcApi value; private Holder() {} }
}
