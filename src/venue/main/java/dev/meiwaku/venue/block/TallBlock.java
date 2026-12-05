package dev.meiwaku.venue.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 2ブロック高。maps は下側1ブロックだけ置く → 置かれた時（onPlace）に上半分を自動で生やす。 */
public abstract class TallBlock extends VenueBlock {
	public static final BooleanProperty UPPER = BooleanProperty.create("upper");

	protected TallBlock(Properties props, VoxelShape northShape) {
		super(props, northShape);
		this.registerDefaultState(this.defaultBlockState().setValue(UPPER, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(UPPER);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!state.getValue(UPPER) && !level.isClientSide() && !oldState.is(this)) {
			BlockPos up = pos.above();
			if (level.getBlockState(up).isAir()) level.setBlock(up, state.setValue(UPPER, true), 3);
		}
		if (!state.getValue(UPPER)) this.onLowerPlaced(state, level, pos);
	}

	/** 保険: setBlock / clone などで下だけ置かれても、ランダム tick（近くにプレイヤーがいる間）で上半分を生やし、tick の予約も取り直す。 */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(UPPER)) return;
		this.ensureUpper(state, level, pos);
		this.onLowerPlaced(state, level, pos);
	}

	/** 下段で、上が空気なら上半分を生やす。 */
	protected void ensureUpper(BlockState state, Level level, BlockPos pos) {
		if (state.getValue(UPPER) || level.isClientSide()) return;
		BlockPos up = pos.above();
		if (level.getBlockState(up).isAir()) level.setBlock(up, state.setValue(UPPER, true), 3);
	}

	/** 下半分が置かれた直後（tick の予約などに使う）。 */
	protected void onLowerPlaced(BlockState state, Level level, BlockPos pos) {}

	/** 下が壊れたら上も消える（上が壊れても下は残る）。 */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos npos, BlockState nstate, RandomSource random) {
		if (state.getValue(UPPER) && dir == Direction.DOWN && !(nstate.is(this) && !nstate.getValue(UPPER))) return Blocks.AIR.defaultBlockState();
		return state;
	}

	/** 上下の両方の状態を同じ値に更新する。 */
	protected static <T extends Comparable<T>> void setBoth(Level level, BlockPos lowerPos, BlockState lower,
			net.minecraft.world.level.block.state.properties.Property<T> p, T v) {
		level.setBlock(lowerPos, lower.setValue(p, v), 3);
		BlockState up = level.getBlockState(lowerPos.above());
		if (up.is(lower.getBlock())) level.setBlock(lowerPos.above(), up.setValue(p, v), 3);
	}
}
