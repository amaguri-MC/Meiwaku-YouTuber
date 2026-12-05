package dev.meiwaku.extra.block;

import dev.meiwaku.extra.service.TrashService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** ゴミ（空き缶・紙くず・ペットボトル・お菓子の袋）。床に置かれた小さな薄いモデル。右クリック／殴ると拾える。 */
public class TrashBlock extends Block {
	public enum Kind implements StringRepresentable {
		CAN("can"), PAPER("paper"), BOTTLE("bottle"), SNACK("snack");
		private final String id;
		Kind(String id) { this.id = id; }
		@Override public String getSerializedName() { return this.id; }
	}

	public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 4, 13);

	public TrashBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(KIND, Kind.CAN));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos b = pos.below();
		return level.getBlockState(b).isFaceSturdy(level, b, Direction.UP);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (player instanceof ServerPlayer sp) TrashService.pickup(sp, pos);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) return;
		if (player instanceof ServerPlayer sp) TrashService.pickup(sp, pos);
	}
}
