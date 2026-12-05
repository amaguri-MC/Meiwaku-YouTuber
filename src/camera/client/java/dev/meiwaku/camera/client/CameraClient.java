package dev.meiwaku.camera.client;

import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.drone.DroneRegistry;
import dev.meiwaku.camera.net.DroneStatePayload;
import dev.meiwaku.camera.net.RecStatePayload;
import dev.meiwaku.camera.net.StandCountPayload;
import dev.meiwaku.camera.net.ViewPayload;
import dev.meiwaku.camera.stand.StandRegistry;
import dev.meiwaku.core.Meiwaku;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** カメラ担当（クライアント）。録画中のカメラ送信・録画状態の受信・ファインダー HUD・ドローン・スタンドの描画。 */
public class CameraClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(CameraClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(RecStatePayload.TYPE,
			(payload, context) -> context.client().execute(() -> RecState.set(payload)));
		ClientPlayNetworking.registerGlobalReceiver(StandCountPayload.TYPE,
			(payload, context) -> context.client().execute(() -> RecState.setStands(payload.count())));
		ClientPlayNetworking.registerGlobalReceiver(DroneStatePayload.TYPE,
			(payload, context) -> context.client().execute(() -> DroneClient.onState(payload)));
		EntityRendererRegistry.register(DroneRegistry.DRONE, DroneRenderer::new);
		EntityRendererRegistry.register(StandRegistry.CAMERA_STAND, StandRenderer::new);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			DroneClient.reset();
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
		DroneClient.tick(mc);
		if (mc.player == null || !RecState.recording()) return;
		// 録画中は「実際に画面に映っているカメラ」をサーバーへ送る（サーバーはそのまま CameraFrame にする）
		Camera cam = mc.gameRenderer.mainCamera();
		if (!cam.isInitialized() || !ClientPlayNetworking.canSend(ViewPayload.TYPE)) return;
		Vec3 pos = cam.position();
		CameraType type = mc.options.getCameraType();
		int perspective = type == CameraType.FIRST_PERSON ? 0 : type == CameraType.THIRD_PERSON_BACK ? 1 : 2;
		ClientPlayNetworking.send(new ViewPayload(pos.x, pos.y, pos.z, cam.yRot(), cam.xRot(), cam.getFov(), perspective));
	}
}
