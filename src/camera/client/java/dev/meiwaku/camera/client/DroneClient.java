package dev.meiwaku.camera.client;

import dev.meiwaku.camera.net.DroneInputPayload;
import dev.meiwaku.camera.net.DroneStatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** ドローン操縦（クライアント）。視点をドローンに移し、キー入力をサーバーへ送る。操縦者の体は動かさない。 */
public final class DroneClient {
	private static boolean controlling;
	private static int droneId = -1;
	private static int battery, height, distance;
	private static boolean cameraSet;

	public static boolean controlling() { return controlling; }
	public static int battery() { return battery; }
	public static int height() { return height; }
	public static int distance() { return distance; }

	static void onState(DroneStatePayload p) {
		Minecraft mc = Minecraft.getInstance();
		battery = p.battery();
		height = p.height();
		distance = p.distance();
		if (p.piloting()) {
			if (!controlling) cameraSet = false;
			controlling = true;
			droneId = p.entityId();
			attachCamera(mc);
		} else {
			release(mc);
		}
	}

	private static void attachCamera(Minecraft mc) {
		if (mc.level == null) return;
		Entity d = mc.level.getEntity(droneId);
		if (d != null) {
			mc.setCameraEntity(d);
			cameraSet = true;
		}
	}

	private static void release(Minecraft mc) {
		controlling = false;
		droneId = -1;
		cameraSet = false;
		if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
	}

	/** 切断時。 */
	static void reset() {
		controlling = false;
		droneId = -1;
		cameraSet = false;
	}

	static void tick(Minecraft mc) {
		if (!controlling) return;
		if (mc.player == null || mc.level == null) { reset(); return; }
		if (!cameraSet) attachCamera(mc); // ドローン実体が届くまで待つ
		boolean exit = mc.gui.screen() != null; // ESC などで画面が開いたら戻る
		int fwd = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
		int strafe = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
		int up = (mc.options.keyJump.isDown() ? 1 : 0) - (mc.options.keyShift.isDown() ? 1 : 0);
		if (ClientPlayNetworking.canSend(DroneInputPayload.TYPE)) {
			ClientPlayNetworking.send(new DroneInputPayload(fwd, strafe, up, mc.player.getYRot(), mc.player.getXRot(), exit));
		}
	}

	private DroneClient() {}
}
