package dev.meiwaku.venue.block;

import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.service.GymService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 体育マット。落下ダメージ無効で、高いところから落ちると大きく跳ねる（大ジャンプ）。 */
public class GymMatBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 5, 16);

	public GymMatBlock(Properties props) { super(props); }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

	/** 落下ダメージなし（super を呼ばない）。しゃがんでいなければ跳ねる。 */
	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
		if (fallDistance < 0.9 || entity.isShiftKeyDown() || !(level instanceof ServerLevel sl)) return;
		double vy = Math.min(1.35, 0.4 + Math.sqrt(fallDistance) * 0.42);
		Vec3 v = entity.getDeltaMovement();
		entity.setDeltaMovement(v.x, vy, v.z);
		entity.hurtMarked = true;
		Fx.sound(sl, Vec3.atCenterOf(pos), VenueSounds.BOING, 1.0F, 0.8F + (float) Math.min(0.6, fallDistance * 0.1));
		if (entity instanceof ServerPlayer p && vy >= 1.0) GymService.onBigJump(sl, p);
	}
}
