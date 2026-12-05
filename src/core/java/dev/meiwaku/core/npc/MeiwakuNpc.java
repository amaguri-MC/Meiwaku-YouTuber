package dev.meiwaku.core.npc;

import net.minecraft.world.entity.Entity;

/** npc 担当の NPC 実体が実装する。他担当は {@code entity instanceof MeiwakuNpc} で判定して呼ぶ。 */
public interface MeiwakuNpc {
	NpcRole role();

	/** 反応させる（サーバー側）。cause は原因のプレイヤー等。 */
	void react(Reaction reaction, Entity cause);

	/** 座っている最中か。 */
	boolean isSitting();
}
