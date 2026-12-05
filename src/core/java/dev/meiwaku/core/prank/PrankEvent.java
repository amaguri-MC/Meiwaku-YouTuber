package dev.meiwaku.core.prank;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 撮れ高の出来事。
 * @param actor     起こしたプレイヤー（いなければ null）
 * @param victim    巻き込まれた実体（NPC・車など。いなければ null）
 * @param intensity 規模 0.5〜3.0 くらい（1.0 が普通。崩れた棚の数などで増やす）
 * @param detail    コメント生成用の補足（例: 商品名 "コーラ"、役 "TEACHER"）。無ければ ""
 */
public record PrankEvent(ServerLevel level, PrankType type, Vec3 pos, UUID actor,
		Entity victim, float intensity, String detail) {
	public static PrankEvent of(ServerLevel level, PrankType type, Vec3 pos, UUID actor) {
		return new PrankEvent(level, type, pos, actor, null, 1.0F, "");
	}
}
