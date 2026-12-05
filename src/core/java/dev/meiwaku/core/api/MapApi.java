package dev.meiwaku.core.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** maps 担当が実装して {@link #set} する。npc 担当（警備員に捕まったら外へつまみ出す）が呼ぶ。 */
public interface MapApi {
	/** pos がどのマップの中か（"mall" "furniture" "road" "office" "staffroom"）。外なら empty。 */
	Optional<String> mapAt(ServerLevel level, BlockPos pos);

	/** pos を含むマップの出口（つまみ出し先）。外なら empty。 */
	Optional<Vec3> exitPoint(ServerLevel level, BlockPos pos);

	/** /meiwaku start で立つ場所（建てた街の道路の出口。無ければ最後に建てたマップの出口）。何も建っていなければ empty。 */
	default Optional<Vec3> startPoint(ServerLevel level) { return Optional.empty(); }

	Holder HOLDER = new Holder();

	static MapApi get() { return HOLDER.value; }
	static void set(MapApi api) { HOLDER.value = api; }

	final class Holder { private MapApi value; private Holder() {} }
}
