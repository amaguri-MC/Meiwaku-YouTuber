package dev.meiwaku.venue.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.venue.VenueItems;
import dev.meiwaku.venue.entity.TrainEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 電車の描画。3ブロック長の区画モデル（items/train_cab, train_body_closed|half|open）を6つ並べて18ブロックの3両編成にする。
 * 区画モデルの原点は 48 角の中心。床が実体の足元に来るよう 1.5 ブロック持ち上げる。
 */
public class TrainRenderer extends EntityRenderer<TrainEntity, TrainRenderer.TrainState> {
	public static class TrainState extends EntityRenderState {
		public final ItemStackRenderState cab = new ItemStackRenderState();
		public final ItemStackRenderState body = new ItemStackRenderState();
		public boolean visible;
		public boolean alongX;
	}

	private final ItemModelResolver resolver;

	public TrainRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.resolver = context.getItemModelResolver();
		this.shadowRadius = 0.0F;
	}

	@Override
	public TrainState createRenderState() { return new TrainState(); }

	private static ItemStack model(String id) {
		ItemStack st = new ItemStack(VenueItems.MEDAL);
		st.set(DataComponents.ITEM_MODEL, Meiwaku.id(id));
		return st;
	}

	@Override
	public void extractRenderState(TrainEntity entity, TrainState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.visible = entity.isTrainVisible();
		state.alongX = entity.isAlongX();
		if (!state.visible) return;
		double d = entity.doorOpen();
		String body = d < 0.15 ? "train_body_closed" : d < 0.85 ? "train_body_half" : "train_body_open";
		this.resolver.updateForNonLiving(state.cab, model("train_cab"), ItemDisplayContext.FIXED, entity);
		this.resolver.updateForNonLiving(state.body, model(body), ItemDisplayContext.FIXED, entity);
	}

	@Override
	protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(TrainEntity entity) {
		return entity.getBoundingBox().inflate(0.0, 0.0, 0.0).expandTowards(0.0, TrainEntity.BODY_HEIGHT + 1.0, 0.0);
	}

	@Override
	public void submit(TrainState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visible) {
			pose.pushPose();
			if (state.alongX) pose.mulPose(Axis.YP.rotationDegrees(90.0F));
			double[] offs = {-7.5, -4.5, -1.5, 1.5, 4.5, 7.5};
			for (int i = 0; i < offs.length; i++) {
				boolean cab = i == 0 || i == offs.length - 1;
				pose.pushPose();
				pose.translate(0.0, 1.5, offs[i]);
				if (i == offs.length - 1) pose.mulPose(Axis.YP.rotationDegrees(180.0F));
				(cab ? state.cab : state.body).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
				pose.popPose();
			}
			pose.popPose();
		}
		super.submit(state, pose, collector, camera);
	}
}
