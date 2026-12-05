package dev.meiwaku.camera.client;

import dev.meiwaku.camera.net.SelfiePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** 自撮りの状態（クライアント）。Camera への Mixin とキー処理が見る。 */
public final class SelfieClient {
	private static boolean active;

	public static boolean isActive() { return active; }

	/** 切り替えてサーバーへ知らせる（変わったときだけ送る）。 */
	public static void set(boolean on) {
		if (active == on) return;
		active = on;
		if (ClientPlayNetworking.canSend(SelfiePayload.TYPE)) ClientPlayNetworking.send(new SelfiePayload(on));
	}

	/** 切断時など。サーバーへは送らない。 */
	static void reset() { active = false; }

	private SelfieClient() {}
}
