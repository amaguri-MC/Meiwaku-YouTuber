package dev.meiwaku.replay.client;

import dev.meiwaku.replay.net.ReplayChunkPayload;
import dev.meiwaku.replay.net.ReplayEndPayload;
import dev.meiwaku.replay.net.ReplayStartPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** replay 担当: リプレイ視聴のクライアント側（受信・再生エンジン・視聴画面）。 */
public final class ReplayClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ReplayStartPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ReplayPlayer.onStart(context.client(), payload)));
		ClientPlayNetworking.registerGlobalReceiver(ReplayChunkPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ReplayPlayer.onChunk(context.client(), payload)));
		ClientPlayNetworking.registerGlobalReceiver(ReplayEndPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ReplayPlayer.onEnd(context.client())));

		// 位置・ゴースト・音は Level の tick の後（END）に進める
		ClientTickEvents.END_CLIENT_TICK.register(ReplayPlayer::tick);

		// 切断: サーバーは LEAVE で視聴者を元に戻す。こちらは見た目（HUD・カメラ・FOV・画面）だけ戻す。
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ReplayPlayer.finish(client, false));
	}
}
