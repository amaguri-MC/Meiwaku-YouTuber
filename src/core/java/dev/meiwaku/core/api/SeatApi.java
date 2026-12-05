package dev.meiwaku.core.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * 椅子に座らせる。props 担当が実装して {@link #set} する。npc 担当（NPC が座る）と props 担当（プレイヤーが座る）が呼ぶ。
 * 座れる場所 = ブロックタグ meiwaku:seats（props 担当が定義）。
 * 実装側の責任: 座席実体を出して乗せる／座面か真上にブーブークッションがあれば鳴らして PrankEvent(WHOOPEE_SIT) を出し、
 * 座った者が MeiwakuNpc なら react(EMBARRASSED) を呼ぶ。
 */
public interface SeatApi {
	/** seat に rider を座らせる。座れたら true（既に誰かが座っていれば false）。 */
	boolean sit(ServerLevel level, BlockPos seat, Entity rider);

	/** seat に誰か座っているか。 */
	boolean isOccupied(ServerLevel level, BlockPos seat);

	Holder HOLDER = new Holder();

	static SeatApi get() { return HOLDER.value; }
	static void set(SeatApi api) { HOLDER.value = api; }

	final class Holder { private SeatApi value; private Holder() {} }
}
