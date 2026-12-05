package dev.meiwaku.props.block;

import dev.meiwaku.props.service.SeatService;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 家具ブロック（chair / office_chair / sofa / school_chair / office_desk / teacher_desk / copy_machine）。
 * facing は「座る人・正面が向く方角」。座れるものは座面の高さ(seatHeight>=0)を持ち、右クリックで座れる。
 */
public class FurnitureBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	private final Map<Direction, VoxelShape> shapes;
	private final double seatHeight;

	/** @param northShape facing=north のときの形（座面側が北、背もたれ・奥が南）。seatHeight は座面の高さ(ブロック単位)。座れないなら負。 */
	public FurnitureBlock(Properties props, VoxelShape northShape, double seatHeight) {
		super(props);
		this.shapes = Shapes.rotateHorizontal(northShape);
		this.seatHeight = seatHeight;
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	public double seatHeight() { return this.seatHeight; }

	public boolean isSeat() { return this.seatHeight >= 0.0; }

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

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!this.isSeat()) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (player.isSecondaryUseActive()) return InteractionResult.PASS;
		if (level instanceof ServerLevel sl) SeatService.INSTANCE.sitPlayer(sl, pos, player);
		return InteractionResult.SUCCESS_SERVER;
	}
}
