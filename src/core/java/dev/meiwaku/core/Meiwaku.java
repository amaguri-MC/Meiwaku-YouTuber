package dev.meiwaku.core;

import dev.meiwaku.core.replay.RecordingStore;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 共通部（司令塔担当）。各担当は自分の entrypoint を持つ（fabric.mod.json 参照）。 */
public final class Meiwaku implements ModInitializer {
	public static final String MODID = "meiwaku";
	public static final Logger LOG = LoggerFactory.getLogger("meiwaku");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MODID, path);
	}

	@Override
	public void onInitialize() {
		MeiwakuComponents.init();
		MeiwakuTab.init();
		RecordingStore.init();
	}
}
