package dev.meiwaku.props.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meiwaku.props.ModItems;
import dev.meiwaku.props.entity.ShoppingCartEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** ショッピングカートの描画。アイテム shopping_cart の立体モデル（models/item/shopping_cart.json）を実体の向きで描く。 */
public class ShoppingCartRenderer extends EntityRenderer<ShoppingCartEntity, ShoppingCartRenderer.CartRenderState> {
	public static class CartRenderState extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public float yRot;
	}

	private final ItemModelResolver itemModelResolver;

	public ShoppingCartRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
		this.shadowRadius = 0.5F;
	}

	@Override
	public CartRenderState createRenderState() {
		return new CartRenderState();
	}

	@Override
	public void extractRenderState(ShoppingCartEntity entity, CartRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.yRot = entity.getYRot(partialTick);
		this.itemModelResolver.updateForNonLiving(state.item, new ItemStack(ModItems.SHOPPING_CART), ItemDisplayContext.FIXED, entity);
	}

	@Override
	public void submit(CartRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.0, 0.5, 0.0); // モデルは 16 角の立方体の中心が原点
		pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
