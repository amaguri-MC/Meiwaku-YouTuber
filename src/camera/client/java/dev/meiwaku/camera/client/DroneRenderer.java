package dev.meiwaku.camera.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meiwaku.camera.drone.DroneEntity;
import dev.meiwaku.camera.drone.DroneRegistry;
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

/** ドローンの描画。アイテム drone の立体モデル（models/item/drone.json、小さなクアッドコプター）を実体の向きで描く。 */
public class DroneRenderer extends EntityRenderer<DroneEntity, DroneRenderer.DroneRenderState> {
	public static class DroneRenderState extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public float yRot;
		public float xRot;
	}

	private final ItemModelResolver itemModelResolver;

	public DroneRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
		this.shadowRadius = 0.25F;
	}

	@Override
	public DroneRenderState createRenderState() {
		return new DroneRenderState();
	}

	@Override
	public void extractRenderState(DroneEntity entity, DroneRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.yRot = entity.getYRot(partialTick);
		state.xRot = entity.getXRot(partialTick);
		this.itemModelResolver.updateForNonLiving(state.item, new ItemStack(DroneRegistry.DRONE_ITEM), ItemDisplayContext.FIXED, entity);
	}

	@Override
	public void submit(DroneRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.0, 0.12, 0.0); // モデルは 16 角の立方体の中心が原点
		pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
		pose.mulPose(Axis.XP.rotationDegrees(Math.max(-20.0F, Math.min(20.0F, state.xRot * 0.3F)))); // 見下ろすと少し前傾
		pose.scale(0.8F, 0.8F, 0.8F);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
