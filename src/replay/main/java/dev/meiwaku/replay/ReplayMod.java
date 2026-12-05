package dev.meiwaku.replay;

import dev.meiwaku.core.api.ReplayApi;
import dev.meiwaku.replay.net.ReplayChunkPayload;
import dev.meiwaku.replay.net.ReplayEndPayload;
import dev.meiwaku.replay.net.ReplayExitPayload;
import dev.meiwaku.replay.net.ReplayStartPayload;
import dev.meiwaku.replay.net.ReplaySyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** replay 担当: 録画クリップのリプレイ視聴（サーバー側と共通部）。 */
public final class ReplayMod implements ModInitializer {
	@Override
	public void onInitialize() {
		ReplaySounds.init();

		PayloadTypeRegistry.clientboundPlay().register(ReplayStartPayload.TYPE, ReplayStartPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ReplayChunkPayload.TYPE, ReplayChunkPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ReplayEndPayload.TYPE, ReplayEndPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReplaySyncPayload.TYPE, ReplaySyncPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReplayExitPayload.TYPE, ReplayExitPayload.CODEC);

		ReplayServer.init();
		ReplayApi.set(new ReplayServer());
	}
}
