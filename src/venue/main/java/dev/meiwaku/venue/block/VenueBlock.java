package dev.meiwaku.venue.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** facing つきの舞台ブロックの土台。形は facing=north 基準（使う人が北側に立つ。背面が南）。 */
public abstract class VenueBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	protected final Map<Direction, VoxelShape> shapes;

	protected VenueBlock(Properties props, VoxelShape northShape) {
		super(props);
		this.shapes = Shapes.rotateHorizontal(northShape);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return this.shapes.get(state.getValue(FACING));
	}

	/** 同じ位置を次元をまたいで区別するための記憶用キー。 */
	public static long key(Level level, BlockPos pos) {
		return pos.asLong() ^ ((long) level.dimension().identifier().toString().hashCode() << 40);
	}
}
