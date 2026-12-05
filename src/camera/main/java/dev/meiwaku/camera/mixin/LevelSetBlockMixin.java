package dev.meiwaku.camera.mixin;

import dev.meiwaku.camera.rec.BlockStack;
import dev.meiwaku.camera.rec.CameraService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ブロックの変化を録画に入れる。HEAD で変更前の状態を取っておき、RETURN で成功していれば記録する。
 * setBlock(BlockPos, BlockState, int) は 4 引数版に委ねるので、4 引数版だけを対象にする。
 */
@Mixin(Level.class)
public abstract class LevelSetBlockMixin {
	private static final String SET_BLOCK = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z";

	@Inject(method = SET_BLOCK, at = @At("HEAD"))
	private void meiwaku$before(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
		Level self = (Level) (Object) this;
		if (self.isClientSide() || !(self instanceof ServerLevel)) return;
		BlockStack.push(CameraService.active() ? self.getBlockState(pos) : null);
	}

	@Inject(method = SET_BLOCK, at = @At("RETURN"))
	private void meiwaku$after(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
		Level self = (Level) (Object) this;
		if (self.isClientSide() || !(self instanceof ServerLevel level)) return;
		BlockState old = BlockStack.pop();
		if (old != null && cir.getReturnValueZ() && old != state) {
			CameraService.onBlock(level, pos.immutable(), old, state);
		}
	}
}
