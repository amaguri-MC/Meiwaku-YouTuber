package dev.meiwaku.npc.logic;

import dev.meiwaku.core.npc.NpcRole;
import java.util.Locale;

/** 役ごとのスキン枚数と、テクスチャのファイル名（サーバー・クライアント共通）。tools/npc/gen_skins.py と揃える。 */
public final class NpcSkins {
	public static int count(NpcRole role) {
		return switch (role) {
			case SHOPPER -> 8;
			case PEDESTRIAN -> 6;
			case CLERK, OFFICE_WORKER -> 4;
			default -> 3;
		};
	}

	/** 例: textures/entity/npc/clerk_2.png（名前空間 meiwaku）。 */
	public static String path(NpcRole role, int look) {
		int n = count(role);
		return "textures/entity/npc/" + role.name().toLowerCase(Locale.ROOT) + "_" + Math.floorMod(look, n) + ".png";
	}

	public static final int CAR_COLORS = 8;

	public static String carPath(int color) {
		return "textures/entity/car/car_" + Math.floorMod(color, CAR_COLORS) + ".png";
	}

	private NpcSkins() {}
}
