package dev.meiwaku.venue.client;

import dev.meiwaku.venue.VenueEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** venue のクライアント側: 電車の描画。 */
public class VenueClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(VenueEntities.TRAIN, TrainRenderer::new);
	}
}
