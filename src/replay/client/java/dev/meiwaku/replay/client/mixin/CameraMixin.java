package dev.meiwaku.replay.client.mixin;

import dev.meiwaku.replay.client.ReplayClientState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** リプレイ視聴中は録画のカメラの FOV を使う。calculateFov は Camera 自身が宣言している（private float calculateFov(float)）。 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void meiwaku$replayFov(float partialTick, CallbackInfoReturnable<Float> cir) {
		float f = ReplayClientState.fov;
		if (ReplayClientState.active && f > 0f) cir.setReturnValue(f);
	}
}
