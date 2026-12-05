package dev.meiwaku.venue.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** 殴ると何か起きるブロック（AttackBlockCallback からサーバー側で呼ぶ）。 */
public interface Punchable {
	void onPunch(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player);
}
