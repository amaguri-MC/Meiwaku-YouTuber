package dev.meiwaku.camera.stand;

import dev.meiwaku.camera.rec.CameraService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** 遠隔録画ボタン。右クリックで、自分が置いた 48 ブロック以内の全スタンドの録画を開始／停止。 */
public class RemoteButtonItem extends Item {
	public RemoteButtonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) CameraService.remoteToggle(sp);
		return InteractionResult.SUCCESS;
	}
}
