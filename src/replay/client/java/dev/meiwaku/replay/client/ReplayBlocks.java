package dev.meiwaku.replay.client;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** 録画に入っているブロック状態の文字列 → BlockState。 */
final class ReplayBlocks {
	/** 読めなければ null。 */
	static BlockState parse(String s) {
		if (s == null || s.isEmpty()) return null;
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, s, false).blockState();
		} catch (Exception e) {
			return null;
		}
	}

	private ReplayBlocks() {}
}
