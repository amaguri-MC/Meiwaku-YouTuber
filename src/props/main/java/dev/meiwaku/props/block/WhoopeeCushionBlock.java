package dev.meiwaku.props.block;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.entity.SeatEntity;
import dev.meiwaku.props.service.SeatService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * ブーブークッション。誰か（NPC・プレイヤー）が座る／上に乗る／しゃがむとブーッ。
 * 鳴ると空気が抜け、3秒で膨らみ直す（何度でも鳴る）。椅子などの座面の上に載せると lowered=true で7px下がる。
 */
public class WhoopeeCushionBlock extends Block {
	public static final BooleanProperty INFLATED = BooleanProperty.create("inflated");
	public static final BooleanProperty LOWERED = BooleanProperty.create("lowered");
	public static final int REINFLATE_TICKS = 60;

	private static final VoxelShape INFLATED_SHAPE = Block.box(2, 0, 3, 14, 3, 13);
	private static final VoxelShape FLAT_SHAPE = Block.box(1, 0, 2, 15, 1, 14);
	private static final VoxelShape LOWERED_SHAPE = Block.box(1, 0, 2, 15, 1, 14);

	public WhoopeeCushionBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(INFLATED, true).setValue(LOWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(INFLATED, LOWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockState below = ctx.getLevel().getBlockState(ctx.getClickedPos().below());
		return this.defaultBlockState().setValue(LOWERED, SeatService.isSeatSurface(below));
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos b = pos.below();
		BlockState below = level.getBlockState(b);
		return !below.isAir() && (below.isFaceSturdy(level, b, Direction.UP) || SeatService.isSeatSurface(below));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (state.getValue(LOWERED)) return LOWERED_SHAPE;
		return state.getValue(INFLATED) ? INFLATED_SHAPE : FLAT_SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(LOWERED) ? Shapes.empty() : this.getShape(state, level, pos, ctx);
	}

	/** 上に乗った／しゃがんだ（座席経由で座った者は SeatService 側で鳴らすので除く）。 */
	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean precise) {
		if (!(level instanceof ServerLevel sl) || state.getValue(LOWERED) || !state.getValue(INFLATED)) return;
		if (!(entity instanceof LivingEntity) || entity.getVehicle() instanceof SeatEntity) return;
		if (entity.getBoundingBox().minY > pos.getY() + 0.4) return;
		trigger(sl, pos, state, entity);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(INFLATED)) {
			level.setBlock(pos, state.setValue(INFLATED, true), 3);
			Fx.sound(level, Vec3.atCenterOf(pos), ModSounds.PAPER, 0.25F, 1.8F);
		}
	}

	/**
	 * 鳴らす。膨らんでいれば true（ブーッ＋粒子＋空気が抜ける＋WHOOPEE_SIT）。victim は座った／乗った者。
	 */
	public static boolean trigger(ServerLevel level, BlockPos pos, BlockState state, Entity victim) {
		if (!state.is(dev.meiwaku.props.ModBlocks.WHOOPEE_CUSHION) || !state.getValue(INFLATED)) return false;
		level.setBlock(pos, state.setValue(INFLATED, false), 3);
		level.scheduleTick(pos, state.getBlock(), REINFLATE_TICKS);
		RandomSource r = level.getRandom();
		Vec3 at = Vec3.atCenterOf(pos);
		Fx.sound(level, at, ModSounds.WHOOPEE, 1.0F, 0.75F + r.nextFloat() * 0.6F);
		Fx.particles(level, ParticleTypes.POOF, at.add(0, 0.2, 0), 8, 0.25, 0.1, 0.25, 0.04);
		Fx.particles(level, ParticleTypes.SNEEZE, at.add(0, 0.25, 0), 6, 0.2, 0.1, 0.2, 0.02);
		UUID actor = victim instanceof ServerPlayer sp ? sp.getUUID() : Fx.nearestActor(level, at, 32.0);
		Entity cause = actor != null ? level.getPlayerByUUID(actor) : null;
		if (victim instanceof MeiwakuNpc npc) npc.react(Reaction.EMBARRASSED, cause != null ? cause : victim);
		Fx.prank(level, PrankType.WHOOPEE_SIT, at, actor, victim, 1.0F, "");
		return true;
	}
}
