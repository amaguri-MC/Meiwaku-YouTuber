package dev.meiwaku.extra.entity;

import dev.meiwaku.extra.ExtraEntities;
import dev.meiwaku.extra.ExtraItems;
import dev.meiwaku.extra.service.SmokeService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** 投げる煙玉。何かに当たると煙が広がる。 */
public class SmokeBombEntity extends ThrowableItemProjectile {
	public SmokeBombEntity(EntityType<? extends SmokeBombEntity> type, Level level) {
		super(type, level);
	}

	public SmokeBombEntity(Level level, LivingEntity owner, ItemStack stack) {
		super(ExtraEntities.SMOKE_BOMB, owner, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return ExtraItems.SMOKE_BOMB;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel sl && !this.isRemoved()) {
			Entity owner = this.getOwner();
			SmokeService.burst(sl, hit.getLocation(), owner != null ? owner.getUUID() : null);
			this.discard();
		}
	}
}
