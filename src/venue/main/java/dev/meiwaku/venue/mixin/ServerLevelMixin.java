package dev.meiwaku.venue.mixin;

import dev.meiwaku.venue.service.NoiseHub;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 図書館・映画館の「騒がしさ」: ワールドで鳴った音を NoiseHub に渡す（ServerLevel 自身が宣言する playSeededSound に差す）。 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"))
	private void meiwaku$venueNoise(Entity except, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed, CallbackInfo ci) {
		if (source == SoundSource.MUSIC || source == SoundSource.WEATHER || source == SoundSource.AMBIENT) return;
		NoiseHub.onSound((ServerLevel) (Object) this, x, y, z, sound.value().location().getPath(), volume);
	}
}
