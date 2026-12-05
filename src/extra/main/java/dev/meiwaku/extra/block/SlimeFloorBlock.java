package dev.meiwaku.extra.block;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * スライム床（薄い緑の半透明の膜）。friction が氷（0.98）より大きいので上の実体はよく滑る（床の摩擦はプロパティで決まるためクライアントも同じ）。
 * 2 分で乾いて消える。誰かが滑った時（プレイヤーが勢いよく乗る／NPC が滑って転ぶ）に SLIME_SLIP（5 秒に 1 回まで）。
 */
public class SlimeFloorBlock extends Block {
	public static final float FRICTION = 0.995F;
	public static final int LIFETIME_TICKS = 20 * 120;
	private static final int SLIP_COOLDOWN = 20 * 5;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

	private static final Map<ResourceKey<Level>, Long> LAST_SLIP = new HashMap<>();
	private static final Map<UUID, Long> NPC_LAST = new HashMap<>();
	private static final Map<UUID, Long> SOUND_LAST = new HashMap<>();

	public SlimeFloorBlock(Properties props) {
		super(props);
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
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (dir == Direction.DOWN && !this.canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
		return state;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (level instanceof ServerLevel sl && !oldState.is(this)) sl.scheduleTick(pos, this, LIFETIME_TICKS);
	}

	/** 2 分たったら乾いて消える。 */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		Fx.particles(level, ParticleTypes.ITEM_SLIME, Vec3.atCenterOf(pos), 4, 0.3, 0.1, 0.3, 0.0);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean precise) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof LivingEntity) || entity.isPassenger() || !entity.onGround()) return;
		Vec3 v = entity.getKnownMovement();
		double speed = Math.sqrt(v.x * v.x + v.z * v.z);
		long now = sl.getGameTime();
		Vec3 at = entity.position();
		boolean slipped = false;
		if (entity instanceof MeiwakuNpc npc) {
			Long last = NPC_LAST.get(entity.getUUID());
			if (speed > 0.04 && (last == null || now - last > 100) && sl.getRandom().nextInt(25) == 0) {
				NPC_LAST.put(entity.getUUID(), now);
				if (NPC_LAST.size() > 256) NPC_LAST.values().removeIf(t -> now - t > 400);
				UUID near = Fx.nearestActor(sl, at, 32.0);
				Entity cause = near != null ? sl.getPlayerByUUID(near) : null;
				npc.react(Reaction.SLIP_FALL, cause != null ? cause : entity);
				slipped = true;
			}
		} else if (entity instanceof ServerPlayer) {
			Long s = SOUND_LAST.get(entity.getUUID());
			if (speed > 0.08 && (s == null || now - s > 12)) {
				SOUND_LAST.put(entity.getUUID(), now);
				if (SOUND_LAST.size() > 64) SOUND_LAST.values().removeIf(t -> now - t > 200);
				Fx.sound(sl, at, ExtraSounds.NURU, 0.6F, 0.9F + sl.getRandom().nextFloat() * 0.3F);
			}
			slipped = speed > 0.22;
		}
		if (!slipped) return;
		Long lastSlip = LAST_SLIP.get(sl.dimension());
		if (lastSlip != null && now - lastSlip < SLIP_COOLDOWN) return;
		LAST_SLIP.put(sl.dimension(), now);
		Fx.sound(sl, at, ExtraSounds.NURU, 1.0F, 1.0F);
		Fx.particles(sl, ParticleTypes.ITEM_SLIME, at.add(0.0, 0.2, 0.0), 10, 0.3, 0.1, 0.3, 0.05);
		UUID actor = entity instanceof ServerPlayer sp ? sp.getUUID() : Fx.nearestActor(sl, at, 32.0);
		Fx.prank(sl, PrankType.SLIME_SLIP, at, actor, entity, 1.0F, "");
	}
}
