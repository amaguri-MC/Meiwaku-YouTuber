package dev.meiwaku.props.client;

import dev.meiwaku.props.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** props のクライアント側: ショッピングカート（アイテムモデル描画）・座席（描画なし）・ペンキ風船の描画。 */
public class PropsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.SHOPPING_CART, ShoppingCartRenderer::new);
		EntityRendererRegistry.register(ModEntities.SEAT, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.PAINT_BALLOON, ThrownItemRenderer::new);
	}
}
