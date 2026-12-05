package dev.meiwaku.venue.block;

import dev.meiwaku.venue.service.NoiseHub;
import dev.meiwaku.venue.logic.NoiseMeter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** 図書館の壁の「静かに！」メーター。半径16の騒がしさを針と色で見せる（level 0〜4）。実体は NoiseHub のゾーン。 */
public class NoiseMeterBlock extends VenueBlock {
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 4);

	public NoiseMeterBlock(Properties props) {
		super(props, Block.box(1, 2, 13, 15, 14, 16));
		this.registerDefaultState(this.defaultBlockState().setValue(LEVEL, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LEVEL);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (level instanceof ServerLevel sl) sl.scheduleTick(pos, this, 5);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		NoiseHub.Zone z = NoiseHub.touch(level, pos, NoiseHub.Kind.LIBRARY);
		int lv = z.meter.level();
		if (lv != state.getValue(LEVEL)) level.setBlock(pos, state.setValue(LEVEL, lv), 3);
		level.scheduleTick(pos, this, 5);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LEVEL) < 3 || random.nextInt(3) != 0) return;
		net.minecraft.core.Direction f = state.getValue(FACING);
		level.addParticle(ParticleTypes.ANGRY_VILLAGER, pos.getX() + 0.5 + f.getStepX() * 0.6, pos.getY() + 0.9, pos.getZ() + 0.5 + f.getStepZ() * 0.6, 0, 0, 0);
	}
}
