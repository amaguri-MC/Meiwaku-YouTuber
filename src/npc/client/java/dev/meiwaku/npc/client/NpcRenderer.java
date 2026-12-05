package dev.meiwaku.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meiwaku.npc.NpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * NPC の描画。PathfinderMob ＋ 自作 Renderer（人型モデル・役ごとの 64x64 スキン）。
 * 反応のセリフは「名札」の仕組みで頭上に出す（名前そのものは出さない）。
 */
public class NpcRenderer extends MobRenderer<NpcEntity, NpcRenderState, HumanoidModel<NpcRenderState>> {
	public NpcRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HumanoidModel<>(ctx.bakeLayer(NpcClient.NPC_LAYER)), 0.4F);
	}

	@Override
	public NpcRenderState createRenderState() { return new NpcRenderState(); }

	@Override
	public Identifier getTextureLocation(NpcRenderState state) { return NpcClient.skin(state.role, state.look); }

	@Override
	public void extractRenderState(NpcEntity entity, NpcRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTick, this.itemModelResolver);
		state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
		state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
		state.isPassenger = entity.isPassenger();
		state.role = entity.role();
		state.look = entity.look();
		state.fall = Mth.clamp(Mth.lerp(partialTick, (float) entity.fallTicksO, (float) entity.fallTicks) / NpcEntity.FALL_FULL, 0.0F, 1.0F);
		state.blush = entity.isBlushing();
		state.shake = entity.isLaughing() || entity.isAngryLook();
		state.speech = entity.getSpeech();
	}

	/** 笑い・怒りのときは体をぷるぷる震わせる。 */
	@Override
	protected boolean isShaking(NpcRenderState state) { return state.shake || super.isShaking(state); }

	/** 赤面: 全身を赤っぽく。 */
	@Override
	protected int getModelTint(NpcRenderState state) { return state.blush ? 0xFFFF9C9C : super.getModelTint(state); }

	/** 転倒: 横倒し（死亡アニメと同じ向き）。倒れると体の半分が地面に沈むので少し持ち上げる。 */
	@Override
	protected void setupRotations(NpcRenderState state, PoseStack pose, float bodyRot, float scale) {
		super.setupRotations(state, pose, bodyRot, scale);
		if (state.fall > 0.0F) {
			pose.translate(0.0F, 0.3F * state.fall, 0.0F);
			pose.mulPose(Axis.ZP.rotationDegrees(state.fall * 90.0F));
		}
	}

	@Override
	protected boolean shouldShowName(NpcEntity entity, double distanceToCameraSq) {
		return !entity.getSpeech().isEmpty();
	}

	@Override
	protected Component getNameTag(NpcEntity entity) { return bubble(entity.getSpeech()); }

	/** 先頭1文字が色の記号（S=黄 A=赤 L=水色 E=ピンク K=緑 N=白）。 */
	static Component bubble(String raw) {
		if (raw.isEmpty()) return Component.empty();
		char c = raw.charAt(0);
		String body = raw.substring(1).replace("​", "");
		ChatFormatting color = switch (c) {
			case 'S' -> ChatFormatting.YELLOW;
			case 'A' -> ChatFormatting.RED;
			case 'L' -> ChatFormatting.AQUA;
			case 'E' -> ChatFormatting.LIGHT_PURPLE;
			case 'K' -> ChatFormatting.GREEN;
			default -> ChatFormatting.WHITE;
		};
		return Component.literal("「" + body + "」").withStyle(ChatFormatting.BOLD, color);
	}
}
