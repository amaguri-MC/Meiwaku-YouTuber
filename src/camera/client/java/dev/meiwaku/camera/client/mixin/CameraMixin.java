package dev.meiwaku.camera.client.mixin;

import dev.meiwaku.camera.SelfieMath;
import dev.meiwaku.camera.client.DroneClient;
import dev.meiwaku.camera.drone.DroneEntity;
import dev.meiwaku.camera.client.SelfieClient;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 自撮り: カメラを本人の正面（腕を伸ばした位置）に置いて本人の方を向ける。
 * alignWithEntity（Camera 自身の private メソッド）の最後で位置と向きを上書きし、三人称扱い（detached）にして本人の体を描く。
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;
	@Shadow
	private Level level;
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void meiwaku$selfie(float partialTicks, CallbackInfo ci) {
		if (DroneClient.controlling() && this.entity instanceof DroneEntity) {
			// ドローン視点: 位置はドローン実体（バニラが設定済み）、向きは操縦者のマウス操作
			var self = Minecraft.getInstance().player;
			if (self != null) this.setRotation(self.getViewYRot(partialTicks), self.getViewXRot(partialTicks));
			return;
		}
		if (!SelfieClient.isActive() || this.entity == null || this.level == null) return;
		if (this.entity != Minecraft.getInstance().player) return;
		Vec3 eye = this.entity.getEyePosition(partialTicks);
		float yaw = this.entity.getViewYRot(partialTicks);
		double len = SelfieMath.probeLength();
		Vec3 to = eye.add(SelfieMath.dirX(yaw) * len, 0.0, SelfieMath.dirZ(yaw) * len);
		BlockHitResult hit = this.level.clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this.entity));
		double hitDist = hit.getType() == HitResult.Type.MISS ? -1.0 : hit.getLocation().distanceTo(eye);
		SelfieMath.Pose p = SelfieMath.selfie(eye.x, eye.y, eye.z, yaw, SelfieMath.clipDistance(hitDist));
		this.setPosition(p.x(), p.y(), p.z());
		this.setRotation(p.yaw(), p.pitch());
		this.detached = true;
	}

	/** update の最後でも三人称扱いを保つ（本人の体を描くため）。 */
	@Inject(method = "update(Lnet/minecraft/client/DeltaTracker;)V", at = @At("RETURN"))
	private void meiwaku$keepDetached(net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
		if (SelfieClient.isActive() && this.entity != null && this.entity == Minecraft.getInstance().player) this.detached = true;
	}
}
