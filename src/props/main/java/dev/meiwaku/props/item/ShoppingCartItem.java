package dev.meiwaku.props.item;

import dev.meiwaku.props.ModEntities;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.entity.ShoppingCartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** ショッピングカート。地面を右クリックで置く（実体 shopping_cart）。 */
public class ShoppingCartItem extends Item {
	public ShoppingCartItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
		Vec3 p = Vec3.atBottomCenterOf(at);
		ShoppingCartEntity cart = new ShoppingCartEntity(ModEntities.SHOPPING_CART, level);
		cart.setPos(p.x, p.y, p.z);
		cart.setYRot(ctx.getRotation());
		level.addFreshEntity(cart);
		level.playSound(null, p.x, p.y, p.z, ModSounds.CART_ROLL, SoundSource.BLOCKS, 0.8F, 1.2F);
		if (ctx.getPlayer() != null) ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS_SERVER;
	}
}
