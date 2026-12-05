package dev.meiwaku.extra.item;

import dev.meiwaku.extra.entity.SmokeBombEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 煙玉。投げる。着弾で 8 秒間カラフルな煙が広がる。 */
public class SmokeBombItem extends Item {
	public SmokeBombItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (level instanceof ServerLevel sl) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 0.7F);
			Projectile.spawnProjectileFromRotation(SmokeBombEntity::new, sl, stack, player, 0.0F, 1.0F, 1.0F);
		}
		stack.consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}
}
