package dev.meiwaku.venue.block;

import dev.meiwaku.venue.entity.TrainEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 電車の走路の目印（見えないブロック）。index 0〜15 の順に点を結び、真ん中（7・8番の間）が停止点。
 * 電車の床の高さ = このブロックの下面。index 0 のマーカーが、近くに電車がいなければ電車を出す（電車は保存されない）。
 */
public class TrainRailMarkerBlock extends Block {
	public static final IntegerProperty INDEX = IntegerProperty.create("index", 0, 15);
	private static final VoxelShape SHAPE = Block.box(5, 5, 5, 11, 11, 11);

	public TrainRailMarkerBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(INDEX, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(INDEX); }

	@Override
	protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return net.minecraft.world.phys.shapes.Shapes.empty();
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (state.getValue(INDEX) == 0 && level instanceof ServerLevel sl) sl.scheduleTick(pos, this, 40);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(INDEX) != 0) return;
		if (TrainEntity.isHeld(level, pos)) { level.scheduleTick(pos, this, 100); return; }   // 走路が塞がっている間は出さない
		AABB zone = new AABB(pos).inflate(110.0, 12.0, 110.0);
		if (level.getEntitiesOfClass(TrainEntity.class, zone).isEmpty()) TrainEntity.spawnAt(level, pos);
		level.scheduleTick(pos, this, 100);
	}
}
