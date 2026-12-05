package dev.meiwaku.camera.drone;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** ドローン。地面を右クリックで置く。置いたあとはカメラを持って Shift+右クリックで操縦。 */
public class DroneItem extends Item {
	public DroneItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
		Vec3 p = Vec3.atBottomCenterOf(at);
		DroneEntity drone = new DroneEntity(DroneRegistry.DRONE, level);
		drone.setPos(p.x, p.y, p.z);
		drone.setYRot(ctx.getRotation());
		if (ctx.getPlayer() != null) drone.setOwner(ctx.getPlayer().getUUID());
		level.addFreshEntity(drone);
		level.playSound(null, p.x, p.y, p.z, DroneRegistry.PROP, SoundSource.BLOCKS, 0.6F, 1.4F);
		if (ctx.getPlayer() != null) ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS_SERVER;
	}
}
