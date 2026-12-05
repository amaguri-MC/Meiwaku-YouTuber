package dev.meiwaku.camera.mixin;

import dev.meiwaku.camera.rec.CameraService;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** サーバーが鳴らした音を録画に入れる。playSeededSound は ServerLevel 自身の宣言（座標版とエンティティ版の2つ）。 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSoundMixin {
	@Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
		at = @At("HEAD"))
	private void meiwaku$recordSound(Entity except, double x, double y, double z, Holder<SoundEvent> sound,
			SoundSource source, float volume, float pitch, long seed, CallbackInfo ci) {
		if (!CameraService.active()) return;
		CameraService.onSound((ServerLevel) (Object) this, x, y, z, sound.value().location().toString(), volume, pitch);
	}

	@Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
		at = @At("HEAD"))
	private void meiwaku$recordEntitySound(Entity except, Entity source, Holder<SoundEvent> sound,
			SoundSource category, float volume, float pitch, long seed, CallbackInfo ci) {
		if (!CameraService.active()) return;
		CameraService.onSound((ServerLevel) (Object) this, source.getX(), source.getY(), source.getZ(),
			sound.value().location().toString(), volume, pitch);
	}
}
