package dev.meiwaku.extra.client;

import dev.meiwaku.extra.ExtraEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** extra のクライアント側: rolling_chair（アイテムモデル描画）と smoke_bomb（投げ物）の描画。 */
public class ExtraClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ExtraEntities.ROLLING_CHAIR, RollingChairRenderer::new);
		EntityRendererRegistry.register(ExtraEntities.SMOKE_BOMB, ThrownItemRenderer::new);
	}
}
