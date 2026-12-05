package dev.meiwaku.props.block;

import dev.meiwaku.props.ModItems;
import dev.meiwaku.props.service.ColaService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 置いたコーラ。phase 0=未開封 / 1=泡立ち中（メントス投入後3秒） / 2=空き瓶。
 * メントスを右クリック（または上に投げ込む）と3秒の泡立ちの後、大噴射する。
 */
public class ColaBottleBlock extends Block {
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);
	public static final int FOAM_TICKS = 60;
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 14, 11);

	public ColaBottleBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(PHASE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PHASE);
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
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.MENTOS) || state.getValue(PHASE) != 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (level instanceof ServerLevel sl) {
			ColaService.addMentos(sl, pos, player.getUUID());
			if (!player.getAbilities().instabuild) stack.shrink(1);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** 投げ込まれたメントス（アイテム実体）を受け取る。 */
	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean precise) {
		if (!(level instanceof ServerLevel sl) || state.getValue(PHASE) != 0 || !(entity instanceof ItemEntity ie)) return;
		ItemStack st = ie.getItem();
		if (!st.is(ModItems.MENTOS)) return;
		java.util.UUID thrower = ie.getOwner() != null ? ie.getOwner().getUUID() : null;
		ColaService.addMentos(sl, pos, thrower);
		st.shrink(1);
		if (st.isEmpty()) ie.discard(); else ie.setItem(st);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PHASE) == 1) ColaService.burst(level, pos);
	}

	/** 泡立ち中の演出（クライアント）。 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(PHASE) != 1) return;
		double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
		for (int i = 0; i < 3; i++) {
			level.addParticle(ParticleTypes.SPLASH, x + (random.nextDouble() - 0.5) * 0.2, y, z + (random.nextDouble() - 0.5) * 0.2,
				(random.nextDouble() - 0.5) * 0.1, 0.2 + random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.1);
		}
		level.addParticle(ParticleTypes.CLOUD, x, y - 0.05, z, 0.0, 0.05, 0.0);
	}
}
