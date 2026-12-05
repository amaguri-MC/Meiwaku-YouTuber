package dev.meiwaku.npc;

import dev.meiwaku.core.api.NpcApi;
import dev.meiwaku.core.prank.PrankEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

/** npc 担当: 街の人（NPC）と車。反応は PrankEvents を購読して起こす。 */
public final class NpcMod implements ModInitializer {
	@Override
	public void onInitialize() {
		NpcSounds.init();
		NpcTypes.init();
		FabricDefaultAttributeRegistry.register(NpcTypes.NPC, NpcEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(NpcTypes.CAR, CarEntity.createAttributes());
		NpcApi.set(new NpcApiImpl());
		PrankEvents.register(NpcReactions::onPrank);
		CommandRegistrationCallback.EVENT.register(NpcCommands::register);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(NpcFavors::tick);
	}
}
