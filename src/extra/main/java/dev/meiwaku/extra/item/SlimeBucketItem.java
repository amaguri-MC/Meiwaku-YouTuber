package dev.meiwaku.extra.item;

import dev.meiwaku.extra.ExtraBlocks;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** スライムバケツ。床（上向きの面）を右クリックすると 3×3 にヌルヌルの膜を撒く（slime_floor）。 */
public class SlimeBucketItem extends Item {
	public SlimeBucketItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
		Level level = ctx.getLevel();
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		BlockPos base = ctx.getClickedPos().above();
		BlockState slime = ExtraBlocks.SLIME_FLOOR.defaultBlockState();
		int placed = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos pos = base.offset(dx, 0, dz);
				BlockState cur = level.getBlockState(pos);
				if (!(cur.isAir() || cur.canBeReplaced())) continue;
				if (!slime.canSurvive(level, pos)) continue;
				level.setBlock(pos, slime, 3);
				placed++;
			}
		}
		if (placed == 0) return InteractionResult.PASS;
		Vec3 at = Vec3.atCenterOf(base);
		Fx.sound(level, at, ExtraSounds.NURU, 1.2F, 0.8F);
		if (level instanceof ServerLevel sl) Fx.particles(sl, ParticleTypes.ITEM_SLIME, at, 20, 1.0, 0.1, 1.0, 0.05);
		if (ctx.getPlayer() != null) ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS_SERVER;
	}
}
