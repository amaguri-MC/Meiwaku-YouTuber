package dev.meiwaku.extra.service;

import dev.meiwaku.extra.elevator.ElevatorService;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import dev.meiwaku.core.prank.PrankEvents;

/** extra 全体のイベント配線（毎 tick の処理・チャット・右クリック・撮れ高イベントの購読・停止時の後始末）。 */
public final class ExtraEvents {
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ExtraEvents::tick);
		ServerMessageEvents.CHAT_MESSAGE.register((msg, sender, bound) -> BroadcastService.onChat(msg, sender));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> DisguiseService.onUseEntity(player, level, hand, entity));
		PrankEvents.register(DisguiseService::onPrank);
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(TrashService::onUseBlock);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CardboardService.onDisconnect(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ElevatorService.clear();
			Ticker.clear();
			BroadcastService.clear();
			DisguiseService.clear();
			CardboardService.clear();
			AlarmService.clear();
			SmokeService.clear();
			TrashService.clear();
		});
	}

	private static void tick(MinecraftServer server) {
		Ticker.tick(server);
		BroadcastService.tick(server);
		DisguiseService.tick(server);
		CardboardService.tick(server);
		AlarmService.tick(server);
		SmokeService.tick(server);
		TrashService.tick(server);
		ElevatorService.tick(server);
	}

	private ExtraEvents() {}
}
