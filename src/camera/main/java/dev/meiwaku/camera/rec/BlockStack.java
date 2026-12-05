package dev.meiwaku.camera.rec;

import java.util.ArrayList;
import net.minecraft.world.level.block.state.BlockState;

/** Level#setBlock の HEAD で積んだ「変更前の状態」を RETURN で取り出す（setBlock は入れ子になるのでスタック）。 */
public final class BlockStack {
	private static final ThreadLocal<ArrayList<BlockState>> STACK = ThreadLocal.withInitial(ArrayList::new);

	/** 変更前の状態を積む。記録しないときは null を積む。 */
	public static void push(BlockState old) {
		ArrayList<BlockState> s = STACK.get();
		if (s.size() > 64) s.clear(); // 例外などで取り出し損ねたぶんの暴走止め
		s.add(old);
	}

	/** 積んだ状態を取り出す（無ければ null）。 */
	public static BlockState pop() {
		ArrayList<BlockState> s = STACK.get();
		return s.isEmpty() ? null : s.remove(s.size() - 1);
	}

	private BlockStack() {}
}
