package dev.meiwaku.camera.client.mixin;

import dev.meiwaku.camera.client.DroneClient;
import dev.meiwaku.camera.drone.DroneEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ドローン操縦中の視点の向き。位置はカメラ実体（ドローン）に従い（バニラが設定済み）、向きだけ操縦者のマウス操作にする。
 * alignWithEntity は Camera 自身の private メソッド。
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void meiwaku$droneView(float partialTicks, CallbackInfo ci) {
		if (!DroneClient.controlling() || !(this.entity instanceof DroneEntity)) return;
		var self = Minecraft.getInstance().player;
		if (self != null) this.setRotation(self.getViewYRot(partialTicks), self.getViewXRot(partialTicks));
	}
}
