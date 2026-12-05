package dev.meiwaku.npc.client;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.npc.NpcTypes;
import dev.meiwaku.npc.logic.NpcSkins;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.Identifier;

/** npc 担当のクライアント側: 実体の描画器とモデルの登録。 */
public final class NpcClient implements ClientModInitializer {
	public static final ModelLayerLocation NPC_LAYER = new ModelLayerLocation(Meiwaku.id("npc"), "main");
	public static final ModelLayerLocation CAR_LAYER = new ModelLayerLocation(Meiwaku.id("car"), "main");

	private static final Identifier[][] SKINS = new Identifier[NpcRole.values().length][];
	private static final Identifier[] CARS = new Identifier[NpcSkins.CAR_COLORS];

	@Override
	public void onInitializeClient() {
		// 人型（クラシックな 64x64 スキン配置: 頭 0,0・帽子 32,0・胴 16,16・腕 40,16・脚 0,16）
		ModelLayerRegistry.registerModelLayer(NPC_LAYER,
			() -> LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 64));
		ModelLayerRegistry.registerModelLayer(CAR_LAYER, CarModel::createLayer);
		EntityRendererRegistry.register(NpcTypes.NPC, NpcRenderer::new);
		EntityRendererRegistry.register(NpcTypes.CAR, CarRenderer::new);
	}

	public static Identifier skin(NpcRole role, int look) {
		int r = role.ordinal();
		if (SKINS[r] == null) {
			Identifier[] a = new Identifier[NpcSkins.count(role)];
			for (int i = 0; i < a.length; i++) a[i] = Meiwaku.id(NpcSkins.path(role, i));
			SKINS[r] = a;
		}
		return SKINS[r][Math.floorMod(look, SKINS[r].length)];
	}

	public static Identifier carTexture(int color) {
		int c = Math.floorMod(color, CARS.length);
		if (CARS[c] == null) CARS[c] = Meiwaku.id(NpcSkins.carPath(c));
		return CARS[c];
	}
}
