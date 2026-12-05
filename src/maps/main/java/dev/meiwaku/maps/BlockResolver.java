package dev.meiwaku.maps;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.maps.data.MapData;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** パレットの状態文字列 → BlockState。props のブロックが無ければ「代わりのバニラ」を使う。 */
final class BlockResolver {
	private static final Set<String> WARNED = new HashSet<>();

	/** turns 回（90°時計回り）回した状態にして解決する。 */
	static BlockState resolve(MapData.Entry e, int turns) {
		if (e.state().equals("minecraft:air")) return Blocks.AIR.defaultBlockState();
		BlockState s = parse(MapData.rotateState(e.state(), turns));
		if (s == null && !e.fallback().isEmpty()) s = parse(MapData.rotateState(e.fallback(), turns));
		if (s == null) {
			if (WARNED.add(e.state())) Meiwaku.LOG.warn("[maps] ブロックが見つからないので石で代用: {}", e.state());
			s = Blocks.STONE.defaultBlockState();
		}
		return s;
	}

	/** 見つからなければ null。 */
	static BlockState parse(String spec) {
		MapData.Parsed p = MapData.parseState(spec);
		Identifier id = Identifier.tryParse(p.id());
		if (id == null) return null;
		Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(id);
		if (block.isEmpty()) return null;
		Block b = block.get();
		BlockState st = b.defaultBlockState();
		for (var en : p.props().entrySet()) {
			Property<?> prop = b.getStateDefinition().getProperty(en.getKey());
			if (prop != null) st = with(st, prop, en.getValue());
		}
		return st;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState st, Property<T> prop, String value) {
		Optional<T> v = prop.getValue(value);
		return v.isPresent() ? st.setValue(prop, v.get()) : st;
	}

	private BlockResolver() {}
}
