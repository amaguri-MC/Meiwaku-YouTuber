package dev.meiwaku.camera.client.mixin;

import dev.meiwaku.camera.client.DroneClient;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ドローン操縦中は、操縦者の体が WASD・ジャンプ・しゃがみで動かないよう入力を空にする
 * （キーは DroneClient が直接読んでドローンへ送る）。KeyboardInput#tick は自身の宣言。
 * keyPresses / moveVector は親 ClientInput のメンバーなので、ClientInput を継承して触る。
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("RETURN"))
	private void meiwaku$freezeBody(CallbackInfo ci) {
		if (DroneClient.controlling()) {
			this.keyPresses = Input.EMPTY;
			this.moveVector = Vec2.ZERO;
		}
	}
}
