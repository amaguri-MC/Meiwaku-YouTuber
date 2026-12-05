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
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(NpcCaptures::tick);
		registerGhostAppearance();
	}

	/** 録画の再生で、NPC の役・スキンと車の色がゴーストに映るようにする（共通コード）。 */
	private static void registerGhostAppearance() {
		dev.meiwaku.core.replay.GhostAppearance.register("meiwaku:npc",
			e -> e instanceof NpcEntity n ? n.role().name() + "|" + n.look() : null,
			(e, extra) -> {
				if (!(e instanceof NpcEntity n)) return;
				int bar = extra.indexOf('|');
				try {
					n.setRole(dev.meiwaku.core.npc.NpcRole.valueOf(bar < 0 ? extra : extra.substring(0, bar))); // 役を先に（スキン枚数が役で決まる）
					if (bar >= 0) n.setLook(Integer.parseInt(extra.substring(bar + 1)));
				} catch (IllegalArgumentException ignored) { }
			});
		dev.meiwaku.core.replay.GhostAppearance.register("meiwaku:car",
			e -> e instanceof CarEntity c ? Integer.toString(c.colorIndex()) : null,
			(e, extra) -> {
				if (!(e instanceof CarEntity c)) return;
				try { c.setColorIndex(Integer.parseInt(extra)); } catch (NumberFormatException ignored) { }
			});
	}
}
