package dev.meiwaku.venue.mixin;

import dev.meiwaku.venue.service.NoiseHub;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ジャンプ（図書館・映画館で騒がしさが上がる）。LivingEntity 自身が宣言する jumpFromGround に差す。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "jumpFromGround", at = @At("HEAD"))
	private void meiwaku$venueJump(CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer p) NoiseHub.onJump(p);
	}
}
