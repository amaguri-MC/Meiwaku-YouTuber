package dev.meiwaku.props.block;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** バナナの皮。踏んだ実体は派手に滑って転ぶ（NPC なら SLIP_FALL）。何度でも滑る（同じ相手は2秒空く）。 */
public class BananaPeelBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 1, 14);
	private static final Map<UUID, Long> LAST = new HashMap<>();

	public BananaPeelBlock(Properties props) {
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
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean precise) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof LivingEntity le) || entity.isPassenger()) return;
		if (entity.getBoundingBox().minY > pos.getY() + 0.5) return;
		long now = sl.getGameTime();
		Long last = LAST.get(entity.getUUID());
		if (last != null && now - last < 40) return;
		LAST.put(entity.getUUID(), now);
		if (LAST.size() > 256) LAST.values().removeIf(t -> now - t > 200);

		Vec3 v = entity.getDeltaMovement();
		Vec3 dir = new Vec3(v.x, 0.0, v.z);
		if (dir.lengthSqr() < 1.0E-4) {
			double a = sl.getRandom().nextDouble() * Math.PI * 2;
			dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
		}
		dir = dir.normalize();
		entity.setDeltaMovement(dir.x * 0.85, 0.42, dir.z * 0.85);
		entity.hurtMarked = true;
		Vec3 at = Vec3.atCenterOf(pos);
		Fx.sound(sl, at, ModSounds.SLIP, 1.0F, 0.9F + sl.getRandom().nextFloat() * 0.3F);
		Fx.particles(sl, ParticleTypes.CLOUD, at.add(0, 0.2, 0), 10, 0.3, 0.1, 0.3, 0.05);
		Fx.particles(sl, ParticleTypes.CRIT, at.add(0, 0.5, 0), 8, 0.3, 0.3, 0.3, 0.2);
		UUID actor = entity instanceof ServerPlayer sp ? sp.getUUID() : Fx.nearestActor(sl, at, 32.0);
		if (entity instanceof MeiwakuNpc npc) {
			Entity cause = actor != null ? sl.getPlayerByUUID(actor) : null;
			npc.react(Reaction.SLIP_FALL, cause != null ? cause : entity);
		} else if (entity instanceof ServerPlayer) {
			le.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2));
		}
		Fx.prank(sl, PrankType.SLIP, at, actor, entity, 1.0F, "");
	}
}
