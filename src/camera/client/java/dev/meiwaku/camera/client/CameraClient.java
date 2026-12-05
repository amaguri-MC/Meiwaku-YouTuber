package dev.meiwaku.camera.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.net.RecStatePayload;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.client.MeiwakuKeys;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** カメラ担当（クライアント）。自撮りキー・録画状態の受信・ファインダー HUD。 */
public class CameraClient implements ClientModInitializer {
	/** key.meiwaku.selfie（初期 V）。 */
	public static KeyMapping selfieKey;

	@Override
	public void onInitializeClient() {
		selfieKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.meiwaku.selfie", InputConstants.KEY_V, MeiwakuKeys.CATEGORY));

		ClientTickEvents.END_CLIENT_TICK.register(CameraClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(RecStatePayload.TYPE,
			(payload, context) -> context.client().execute(() -> RecState.set(payload)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SelfieClient.reset();
			RecState.reset();
		});

		HudElementRegistry.addLast(Meiwaku.id("camera_hud"), new CameraHud());
	}

	/** カメラを手（メイン／オフ）に持っているか。 */
	public static boolean holdsCamera(Player p) {
		return p.getMainHandItem().getItem() == CameraItems.CAMERA || p.getOffhandItem().getItem() == CameraItems.CAMERA;
	}

	private static void tick(Minecraft mc) {
		RecState.tick();
		if (mc.player == null) {
			while (selfieKey.consumeClick()) { /* 捨てる */ }
			SelfieClient.reset();
			return;
		}
		boolean holds = holdsCamera(mc.player);
		while (selfieKey.consumeClick()) {
			if (holds && mc.gui.screen() == null) SelfieClient.set(!SelfieClient.isActive());
		}
		if (!holds && SelfieClient.isActive()) SelfieClient.set(false); // 手から離したら自撮りも終わり
	}
}
