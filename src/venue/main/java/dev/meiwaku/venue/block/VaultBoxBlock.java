package dev.meiwaku.venue.block;

import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.service.GymService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 跳び箱。走ってジャンプして乗る（飛び越える）と大きく跳ぶ。走って突っ込むだけだと転ぶ。
 */
public class VaultBoxBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

	public VaultBoxBlock(Properties props) { super(props); }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (level instanceof ServerLevel sl) sl.scheduleTick(pos, this, 4);
	}

	/** 着地（飛び乗り）: 走っていれば大ジャンプ。 */
	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer p)) { super.fallOn(level, state, pos, entity, fallDistance); return; }
		double sp = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
		if (p.isSprinting() || sp > 0.2) {
			Vec3 look = p.getLookAngle();
			Vec3 h = new Vec3(look.x, 0.0, look.z);
			h = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize().scale(0.75);
			p.setDeltaMovement(h.x, 0.95, h.z);
			p.hurtMarked = true;
			p.fallDistance = 0.0;
			Fx.sound(sl, Vec3.atCenterOf(pos), VenueSounds.BOING, 1.0F, 1.0F);
			Fx.particles(sl, ParticleTypes.CLOUD, Vec3.atCenterOf(pos).add(0, 0.6, 0), 8, 0.3, 0.1, 0.3, 0.05);
			GymService.onVault(sl, p);
		} else {
			super.fallOn(level, state, pos, entity, fallDistance);
		}
	}

	/** 横から走って突っ込んで跳ばなかったら転ぶ。 */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		AABB near = new AABB(pos).inflate(0.55, 0.0, 0.55).setMaxY(pos.getY() + 0.9);
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, near, e -> e.onGround() && !e.isSpectator())) {
			if (p.getY() > pos.getY() + 0.2) continue;
			double sp = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
			if (sp < 0.19 || !p.isSprinting()) continue;
			if (!GymService.tryTrip(level, p)) continue;
			Vec3 away = p.position().subtract(Vec3.atCenterOf(pos));
			Vec3 h = new Vec3(away.x, 0.0, away.z);
			h = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize().scale(0.45);
			p.setDeltaMovement(h.x, 0.3, h.z);
			p.hurtMarked = true;
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, false, false));
			Fx.sound(level, p.position(), VenueSounds.THUD, 1.0F, 0.9F);
			Fx.overlay(p, "ぶつかって転んだ！");
		}
		level.scheduleTick(pos, this, 2);
	}
}
