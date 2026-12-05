package dev.meiwaku.maps;

import dev.meiwaku.core.api.MapApi;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** 街のマップ（大型商業施設・家具屋・道路・オフィス・職員室）をコマンド1つで建てる。 */
public class MapsMod implements ModInitializer {
	@Override
	public void onInitialize() {
		MapApi.set(new MapApiImpl());
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> MapsCommands.register(dispatcher));
		ServerTickEvents.END_SERVER_TICK.register(MapBuilder::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MapBuilder.reset());
	}
}
