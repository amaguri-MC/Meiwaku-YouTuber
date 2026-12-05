package dev.meiwaku.camera.stand;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** カメラスタンド。地面を右クリックで置く。置いた時のプレイヤーの向きでカメラが固定される。 */
public class CameraStandItem extends Item {
	public CameraStandItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
		Vec3 p = Vec3.atBottomCenterOf(at);
		CameraStandEntity stand = new CameraStandEntity(StandRegistry.CAMERA_STAND, level);
		stand.setPos(p.x, p.y, p.z);
		var player = ctx.getPlayer();
		if (player != null) {
			stand.setOwner(player.getUUID(), player.getName().getString());
			stand.setYRot(player.getYRot());
			stand.setXRot(CameraStandEntity.clampPitch(player.getXRot()));
		} else {
			stand.setYRot(ctx.getRotation());
		}
		level.addFreshEntity(stand);
		if (player != null) ctx.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}
}
