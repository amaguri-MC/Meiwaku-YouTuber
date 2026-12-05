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
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * ショッピングカートの描画。複数パーツの組み立て:
 *   本体（金網のかご・赤い持ち手・座席・ロゴ札）+ 4つのキャスター（首振りフォーク + 車輪）。
 * 各パーツは items/shopping_cart_{body,fork,wheel}.json（ITEM_MODEL で指定）の立体モデルで、座標は tools/props/gen_cart.py と同じ。
 * 車輪は走ると回り、前輪は進む方向へ首振りする（角度は ShoppingCartEntity#tickWheels がクライアントで計算）。
 */
public class ShoppingCartRenderer extends EntityRenderer<ShoppingCartEntity, ShoppingCartRenderer.CartRenderState> {
	// gen_cart.py の WHEELS / PIVOT_Y / AXLE_Y と一致させる（モデル px）
	private static final float[][] WHEELS = {{3.0F, -0.5F, 0F}, {13.0F, -0.5F, 0F}, {3.5F, 18.0F, 1F}, {12.5F, 18.0F, 1F}};
	private static final float PIVOT_Y = 3.5F;
	private static final float AXLE_Y = 1.4F;

	public static class CartRenderState extends EntityRenderState {
		public final ItemStackRenderState body = new ItemStackRenderState();
		public final ItemStackRenderState fork = new ItemStackRenderState();
		public final ItemStackRenderState wheel = new ItemStackRenderState();
		public float yRot;
		public float roll;
		public float swivel;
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

	private static ItemStack part(String name) {
		ItemStack st = new ItemStack(ModItems.SHOPPING_CART);
		st.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("meiwaku", "shopping_cart_" + name));
		return st;
	}

	@Override
	public void extractRenderState(ShoppingCartEntity entity, CartRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.yRot = entity.getYRot(partialTick);
		state.roll = Mth.lerp(partialTick, entity.wheelRollO, entity.wheelRoll);
		state.swivel = Mth.lerp(partialTick, entity.swivelO, entity.swivel);
		this.itemModelResolver.updateForNonLiving(state.body, part("body"), ItemDisplayContext.FIXED, entity);
		this.itemModelResolver.updateForNonLiving(state.fork, part("fork"), ItemDisplayContext.FIXED, entity);
		this.itemModelResolver.updateForNonLiving(state.wheel, part("wheel"), ItemDisplayContext.FIXED, entity);
	}

	private void draw(ItemStackRenderState s, CartRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		s.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
	}

	@Override
	public void submit(CartRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
		// 本体（モデルは 16 角の立方体の中心が原点。足元を y=0 に合わせる）
		pose.pushPose();
		pose.translate(0.0, 0.5, 0.0);
		this.draw(state.body, state, pose, collector);
		pose.popPose();
		// キャスター
		for (float[] w : WHEELS) {
			pose.pushPose();
			pose.translate((w[0] - 8.0F) / 16.0F, PIVOT_Y / 16.0F, (w[1] - 8.0F) / 16.0F);
			if (w[2] > 0.5F) pose.mulPose(Axis.YP.rotationDegrees(-state.swivel)); // 前輪だけ進行方向へ
			this.draw(state.fork, state, pose, collector);
			pose.translate(0.0, (AXLE_Y - PIVOT_Y) / 16.0F, 0.0);
			pose.mulPose(Axis.XP.rotationDegrees(state.roll)); // 前進で上側が前へ回る
			this.draw(state.wheel, state, pose, collector);
			pose.popPose();
		}
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
