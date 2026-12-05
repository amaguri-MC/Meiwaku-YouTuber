package dev.meiwaku.npc.client;

import dev.meiwaku.npc.CarEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** 車の描画（自作 EntityModel ＋ 色8種のテクスチャ）。名前は出さない。 */
public class CarRenderer extends MobRenderer<CarEntity, CarRenderState, CarModel> {
	public CarRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new CarModel(ctx.bakeLayer(NpcClient.CAR_LAYER)), 1.2F);
	}

	@Override
	public CarRenderState createRenderState() { return new CarRenderState(); }

	@Override
	public Identifier getTextureLocation(CarRenderState state) { return NpcClient.carTexture(state.color); }

	@Override
	public void extractRenderState(CarEntity entity, CarRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.color = entity.colorIndex();
	}

	@Override
	protected boolean shouldShowName(CarEntity entity, double distanceToCameraSq) { return false; }
}
