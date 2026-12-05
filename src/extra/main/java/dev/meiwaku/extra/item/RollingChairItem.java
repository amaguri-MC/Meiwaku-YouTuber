package dev.meiwaku.extra.item;

import dev.meiwaku.extra.ExtraEntities;
import dev.meiwaku.extra.entity.RollingChairEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** オフィスチェア（キャスター付き）。地面を右クリックで置く（実体 rolling_chair）。 */
public class RollingChairItem extends Item {
	public RollingChairItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
		Vec3 p = Vec3.atBottomCenterOf(at);
		RollingChairEntity chair = new RollingChairEntity(ExtraEntities.ROLLING_CHAIR, level);
		chair.setPos(p.x, p.y, p.z);
		chair.setYRot(ctx.getRotation());
		level.addFreshEntity(chair);
		if (ctx.getPlayer() != null) ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS_SERVER;
	}
}
