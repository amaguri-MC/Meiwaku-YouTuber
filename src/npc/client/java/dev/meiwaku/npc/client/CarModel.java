package dev.meiwaku.npc.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 箱型の車。正面は -Z。テクスチャは 256x128（tools/npc/gen_car.py の BOXES と同じ配置にすること）。
 * 単位はピクセル（1ブロック=16）。地面は PartPose の y=24。
 */
public class CarModel extends EntityModel<CarRenderState> {
	public static final int TEX_W = 256;
	public static final int TEX_H = 128;

	public CarModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartPose ground = PartPose.offset(0.0F, 24.0F, 0.0F);
		// 車体（シャシー）
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0F, -12.0F, -28.0F, 28.0F, 8.0F, 56.0F), ground);
		// キャビン（後ろ寄り。前がボンネット）
		root.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(0, 64).addBox(-12.0F, -22.0F, -8.0F, 24.0F, 10.0F, 26.0F), ground);
		// 前後バンパー
		root.addOrReplaceChild("bumper_front", CubeListBuilder.create().texOffs(110, 64).addBox(-14.0F, -8.0F, -30.0F, 28.0F, 3.0F, 2.0F), ground);
		root.addOrReplaceChild("bumper_rear", CubeListBuilder.create().texOffs(110, 74).addBox(-14.0F, -8.0F, 28.0F, 28.0F, 3.0F, 2.0F), ground);
		// ライト
		root.addOrReplaceChild("light_fl", CubeListBuilder.create().texOffs(170, 20).addBox(-13.0F, -11.0F, -29.0F, 6.0F, 3.0F, 1.0F), ground);
		root.addOrReplaceChild("light_fr", CubeListBuilder.create().texOffs(170, 20).addBox(7.0F, -11.0F, -29.0F, 6.0F, 3.0F, 1.0F), ground);
		root.addOrReplaceChild("light_rl", CubeListBuilder.create().texOffs(190, 20).addBox(-13.0F, -11.0F, 28.0F, 6.0F, 3.0F, 1.0F), ground);
		root.addOrReplaceChild("light_rr", CubeListBuilder.create().texOffs(190, 20).addBox(7.0F, -11.0F, 28.0F, 6.0F, 3.0F, 1.0F), ground);
		// タイヤ4つ（少し外へはみ出す）
		root.addOrReplaceChild("wheel_fl", CubeListBuilder.create().texOffs(170, 0).addBox(11.0F, -8.0F, -22.0F, 4.0F, 8.0F, 8.0F), ground);
		root.addOrReplaceChild("wheel_fr", CubeListBuilder.create().texOffs(170, 0).addBox(-15.0F, -8.0F, -22.0F, 4.0F, 8.0F, 8.0F), ground);
		root.addOrReplaceChild("wheel_rl", CubeListBuilder.create().texOffs(170, 0).addBox(11.0F, -8.0F, 14.0F, 4.0F, 8.0F, 8.0F), ground);
		root.addOrReplaceChild("wheel_rr", CubeListBuilder.create().texOffs(170, 0).addBox(-15.0F, -8.0F, 14.0F, 4.0F, 8.0F, 8.0F), ground);
		return LayerDefinition.create(mesh, TEX_W, TEX_H);
	}
}
