package dev.meiwaku.venue.block;

import dev.meiwaku.venue.service.NoiseHub;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 映画館の大画面のふち飾り。facing = 客席側。半径24ブロックが「上映中」: スクリーン前に動く光の粒子。
 * 上映中に騒ぐと THEATER_STAFF がライトで照らしに来る（実体は NoiseHub の CINEMA ゾーン）。
 */
public class MovieScreenBlock extends VenueBlock {
	private static final int[] COLORS = {0x4F8CFF, 0xFF5A5A, 0xFFE15A, 0xBFD7FF, 0x9B6BFF};

	public MovieScreenBlock(Properties props) {
		super(props, Block.box(0, 0, 13, 16, 16, 16));
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (level instanceof ServerLevel sl) sl.scheduleTick(pos, this, 20);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		NoiseHub.touch(level, pos, NoiseHub.Kind.CINEMA);
		level.scheduleTick(pos, this, 20);
	}

	/** スクリーン前に、映像の照り返しのように動く光の粒子（クライアント）。 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) != 0) return;
		Direction f = state.getValue(FACING);
		double d = 1.0 + random.nextDouble() * 5.0;
		double x = pos.getX() + 0.5 + f.getStepX() * d + (f.getStepZ() != 0 ? (random.nextDouble() - 0.5) * 1.0 : 0.0);
		double z = pos.getZ() + 0.5 + f.getStepZ() * d + (f.getStepX() != 0 ? (random.nextDouble() - 0.5) * 1.0 : 0.0);
		double y = pos.getY() + random.nextDouble();
		level.addParticle(new DustParticleOptions(COLORS[random.nextInt(COLORS.length)], 0.8F), x, y, z, f.getStepX() * 0.01, 0.01, f.getStepZ() * 0.01);
		if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.END_ROD, x, y, z, f.getStepX() * 0.02, 0.0, f.getStepZ() * 0.02);
	}
}
