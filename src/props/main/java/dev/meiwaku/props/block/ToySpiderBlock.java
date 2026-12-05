package dev.meiwaku.props.block;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** おもちゃのクモ。0.5秒ごとに近く（3.5ブロック）の NPC を探して、近づいた NPC を驚かせる（FAKE_SPIDER）。 */
public class ToySpiderBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0.5, 0, 0.5, 15.5, 3.5, 15.5);
	private static final int SCAN_TICKS = 10;
	private static final Map<UUID, Long> SCARED = new HashMap<>();

	public ToySpiderBlock(Properties props) {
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
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!level.isClientSide() && !oldState.is(this)) level.scheduleTick(pos, this, SCAN_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		level.scheduleTick(pos, this, SCAN_TICKS);
		AABB box = new AABB(pos).inflate(3.5, 2.0, 3.5);
		List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof MeiwakuNpc && e.isAlive());
		if (near.isEmpty()) return;
		long now = level.getGameTime();
		Vec3 at = Vec3.atCenterOf(pos);
		for (LivingEntity e : near) {
			Long last = SCARED.get(e.getUUID());
			if (last != null && now - last < 100) continue;
			SCARED.put(e.getUUID(), now);
			if (SCARED.size() > 256) SCARED.values().removeIf(t -> now - t > 400);
			UUID actor = Fx.nearestActor(level, at, 32.0);
			Entity cause = actor != null ? level.getPlayerByUUID(actor) : null;
			((MeiwakuNpc) e).react(Reaction.STARTLED, cause != null ? cause : e);
			Fx.particles(level, ParticleTypes.CRIT, e.position().add(0, e.getBbHeight() + 0.3, 0), 8, 0.3, 0.2, 0.3, 0.1);
			Fx.prank(level, PrankType.FAKE_SPIDER, at, actor, e, 1.0F, "");
		}
	}
}
