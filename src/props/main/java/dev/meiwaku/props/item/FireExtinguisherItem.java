package dev.meiwaku.props.item;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.entity.ShoppingCartEntity;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 消火器。長押しで白い噴射。前方の実体を押し、自分は後ろへ押される。
 * ショッピングカートに乗って使うと超加速（EXTINGUISHER_JET）。
 */
public class FireExtinguisherItem extends Item {
	public FireExtinguisherItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		if (!(level instanceof ServerLevel sl) || !(user instanceof ServerPlayer p)) return;
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.getEyePosition();
		Vec3 nozzle = eye.add(look.scale(0.7)).add(0.0, -0.25, 0.0);
		// 白い噴射（count=0 のとき (dx,dy,dz)*speed が速度）
		for (int i = 0; i < 5; i++) {
			double j = 0.12;
			Vec3 d = look.add((sl.getRandom().nextDouble() - 0.5) * j, (sl.getRandom().nextDouble() - 0.5) * j, (sl.getRandom().nextDouble() - 0.5) * j);
			sl.sendParticles(i % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.POOF, nozzle.x, nozzle.y, nozzle.z, 0, d.x, d.y, d.z, 0.9 + sl.getRandom().nextDouble() * 0.4);
		}
		if (remaining % 4 == 0) Fx.sound(sl, nozzle, ModSounds.JET, 0.8F, 1.0F);

		boolean fire = remaining % 20 == 0;
		Entity first = null;
		// 前方の実体を押す
		AABB cone = new AABB(eye, eye.add(look.scale(6.0))).inflate(1.0);
		for (Entity e : sl.getEntities(p, cone, x -> x.isAlive() && !(x instanceof net.minecraft.world.entity.item.ItemEntity) && x != p.getVehicle())) {
			Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(eye);
			double dist = to.length();
			if (dist > 6.5 || dist < 0.1 || to.normalize().dot(look) < 0.75) continue;
			double k = 0.28 * (1.0 - dist / 8.0);
			e.setDeltaMovement(e.getDeltaMovement().add(look.x * k, 0.03, look.z * k));
			e.hurtMarked = true;
			if (first == null) first = e;
		}
		Entity vehicle = p.getVehicle();
		if (vehicle instanceof ShoppingCartEntity cart) {
			// カートに乗って噴射 → 超加速
			cart.boost(new Vec3(look.x, 0.0, look.z), 0.09);
			if (fire) Fx.prank(sl, PrankType.EXTINGUISHER_JET, p.position(), p.getUUID(), cart, 2.0F, "カート");
		} else {
			// 反動で後ろへ
			Vec3 m = p.getKnownMovement();
			p.setDeltaMovement(m.add(-look.x * 0.07, -look.y * 0.05, -look.z * 0.07));
			p.hurtMarked = true;
			p.fallDistance = Math.min(p.fallDistance, 3.0);
			if (fire) Fx.prank(sl, PrankType.EXTINGUISHER_JET, p.position(), p.getUUID(), first, 1.0F, "");
		}
	}
}
