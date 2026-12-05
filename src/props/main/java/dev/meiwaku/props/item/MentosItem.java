package dev.meiwaku.props.item;

import dev.meiwaku.props.service.ColaService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** メントス。置いたコーラ（cola_bottle）を右クリックで投入、または cola を飲んだ10秒以内に食べると人間ロケット。 */
public class MentosItem extends Item {
	public MentosItem(Properties props) {
		super(props);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack r = super.finishUsingItem(stack, level, entity);
		if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
			ColaService.onAte(sp, sp.level().getServer().getTickCount());
		}
		return r;
	}
}
