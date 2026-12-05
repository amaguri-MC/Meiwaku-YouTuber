package dev.meiwaku.props.entity;

import dev.meiwaku.props.ModEntities;
import dev.meiwaku.props.ModItems;
import dev.meiwaku.props.service.PaintService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 投げるペンキ風船。当たった所（ブロック／実体）にペンキ色の跡を付ける。 */
public class PaintBalloonEntity extends ThrowableItemProjectile {
	private final DyeColor color;

	public PaintBalloonEntity(EntityType<? extends PaintBalloonEntity> type, Level level) {
		super(type, level);
		this.color = DyeColor.byId(this.random.nextInt(16));
	}

	public PaintBalloonEntity(Level level, LivingEntity owner, ItemStack stack) {
		super(ModEntities.PAINT_BALLOON, owner, level, stack);
		this.color = DyeColor.byId(this.random.nextInt(16));
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.PAINT_BALLOON;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel sl && !this.isRemoved()) {
			Entity victim = hit instanceof EntityHitResult ehr ? ehr.getEntity() : null;
			Entity owner = this.getOwner();
			PaintService.splat(sl, hit.getLocation(), this.color, owner != null ? owner.getUUID() : null, victim);
			this.discard();
		}
	}
}
