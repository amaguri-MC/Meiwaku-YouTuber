package dev.meiwaku.camera;

import dev.meiwaku.camera.drone.DroneRegistry;
import dev.meiwaku.camera.drone.DroneService;
import dev.meiwaku.camera.rec.CameraService;
import dev.meiwaku.core.MeiwakuTab;
import net.fabricmc.api.ModInitializer;

/** カメラ担当（main）。アイテム・録画・コマンドを初期化する。 */
public class CameraMod implements ModInitializer {
	@Override
	public void onInitialize() {
		CameraItems.init();
		MeiwakuTab.add(() -> CameraItems.CAMERA);
		MeiwakuTab.add(() -> CameraItems.SD_CARD);
		DroneRegistry.init();
		MeiwakuTab.add(() -> DroneRegistry.DRONE_ITEM);
		MeiwakuTab.setIcon(() -> CameraItems.CAMERA);
		CameraService.init();
		DroneService.init();
		CameraCommands.init();
	}
}
