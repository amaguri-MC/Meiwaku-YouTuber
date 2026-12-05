package dev.meiwaku.camera.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meiwaku.camera.stand.CameraStandEntity;
import dev.meiwaku.camera.stand.StandRegistry;
import java.util.List;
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
import net.minecraft.world.item.component.CustomModelData;

/** カメラスタンドの描画。アイテム camera_stand の立体モデル（三脚＋小さなカメラ）を実体の向きで描く。録画中は赤ランプのモデルに切り替わる。 */
public class StandRenderer extends EntityRenderer<CameraStandEntity, StandRenderer.StandRenderState> {
	private static final CustomModelData REC_LAMP = new CustomModelData(List.of(), List.of(true), List.of(), List.of());

	public static class StandRenderState extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public float yRot;
	}

	private final ItemModelResolver itemModelResolver;

	public StandRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
		this.shadowRadius = 0.3F;
	}

	@Override
	public StandRenderState createRenderState() {
		return new StandRenderState();
	}

	@Override
	public void extractRenderState(CameraStandEntity entity, StandRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.yRot = entity.getYRot(partialTick);
		ItemStack stack = new ItemStack(StandRegistry.STAND_ITEM);
		if (entity.isRecording()) stack.set(DataComponents.CUSTOM_MODEL_DATA, REC_LAMP);
		this.itemModelResolver.updateForNonLiving(state.item, stack, ItemDisplayContext.FIXED, entity);
	}

	@Override
	public void submit(StandRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.0, 0.55, 0.0); // モデルは 16 角の立方体の中心が原点（高さ 16 → 1.1 ブロック）
		pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
		pose.scale(1.1F, 1.1F, 1.1F);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
