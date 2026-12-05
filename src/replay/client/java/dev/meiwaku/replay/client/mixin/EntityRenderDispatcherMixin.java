package dev.meiwaku.replay.client.mixin;

import dev.meiwaku.replay.client.ReplayClientState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * リプレイ視聴中は本物の実体（id が 0 以上）を描かない。ゴーストは負の仮 ID なので描かれる。
 * shouldRender は EntityRenderDispatcher 自身が宣言している。
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void meiwaku$hideRealEntities(Entity entity, Frustum frustum, double camX, double camY, double camZ,
			CallbackInfoReturnable<Boolean> cir) {
		if (ReplayClientState.active && entity.getId() >= 0) cir.setReturnValue(false);
	}
}
