package dev.meiwaku.venue.item;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** ドリンクバーの謎ドリンク。飲むとランダムな軽い効果（吐き気・跳躍・発光・スピード）。 */
public class MysteryDrinkItem extends Item {
	public MysteryDrinkItem(Properties props) { super(props); }

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack r = super.finishUsingItem(stack, level, entity);
		if (!level.isClientSide()) {
			int k = level.getRandom().nextInt(4);
			Holder<MobEffect> eff;
			int ticks, amp = 0;
			String name;
			switch (k) {
				case 0 -> { eff = MobEffects.NAUSEA; ticks = 240; name = "うっ、気持ち悪い…"; }
				case 1 -> { eff = MobEffects.JUMP_BOOST; ticks = 400; amp = 2; name = "足がバネみたいだ！"; }
				case 2 -> { eff = MobEffects.GLOWING; ticks = 600; name = "体がピカピカ光りだした！"; }
				default -> { eff = MobEffects.SPEED; ticks = 400; amp = 1; name = "体が軽い！ 速い！"; }
			}
			entity.addEffect(new MobEffectInstance(eff, ticks, amp));
			if (entity instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("謎ドリンク… " + name));
		}
		return r;
	}
}
