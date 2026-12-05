package dev.meiwaku.maps;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meiwaku.core.Meiwaku;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 建てたマップ（名前・範囲・出口）をワールドに保存する。 */
public class MapStore extends SavedData {
	/** 範囲はブロック座標（両端を含む）。dim は "minecraft:overworld" など。 */
	public record Entry(String name, String dim, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
						double exitX, double exitY, double exitZ,
						double spawnX, double spawnY, double spawnZ) {
		public static final double NO_SPAWN = -1.0e9;

		public boolean hasSpawn() { return spawnY > NO_SPAWN / 2; }

		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("name").forGetter(Entry::name),
			Codec.STRING.fieldOf("dim").forGetter(Entry::dim),
			Codec.INT.fieldOf("min_x").forGetter(Entry::minX),
			Codec.INT.fieldOf("min_y").forGetter(Entry::minY),
			Codec.INT.fieldOf("min_z").forGetter(Entry::minZ),
			Codec.INT.fieldOf("max_x").forGetter(Entry::maxX),
			Codec.INT.fieldOf("max_y").forGetter(Entry::maxY),
			Codec.INT.fieldOf("max_z").forGetter(Entry::maxZ),
			Codec.DOUBLE.fieldOf("exit_x").forGetter(Entry::exitX),
			Codec.DOUBLE.fieldOf("exit_y").forGetter(Entry::exitY),
			Codec.DOUBLE.fieldOf("exit_z").forGetter(Entry::exitZ),
			// 古いデータには無いので省略可（無ければ spawn 無し）
			Codec.DOUBLE.optionalFieldOf("spawn_x", NO_SPAWN).forGetter(Entry::spawnX),
			Codec.DOUBLE.optionalFieldOf("spawn_y", NO_SPAWN).forGetter(Entry::spawnY),
			Codec.DOUBLE.optionalFieldOf("spawn_z", NO_SPAWN).forGetter(Entry::spawnZ)
		).apply(i, Entry::new));

		public boolean contains(String dimension, BlockPos p) {
			return dim.equals(dimension) && p.getX() >= minX && p.getX() <= maxX && p.getY() >= minY && p.getY() <= maxY
				&& p.getZ() >= minZ && p.getZ() <= maxZ;
		}
	}

	public static final Codec<MapStore> CODEC = RecordCodecBuilder.create(i -> i.group(
		Entry.CODEC.listOf().optionalFieldOf("maps", List.of()).forGetter(s -> s.entries)
	).apply(i, MapStore::new));

	public static final SavedDataType<MapStore> TYPE = new SavedDataType<>(
		Meiwaku.id("maps"), MapStore::new, CODEC, DataFixTypes.LEVEL);

	private final List<Entry> entries = new ArrayList<>();

	public MapStore() {}

	private MapStore(List<Entry> list) { entries.addAll(list); }

	public static MapStore get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** 同じ名前・同じディメンションのものは置き換える。 */
	public void put(Entry e) {
		entries.removeIf(o -> o.name().equals(e.name()) && o.dim().equals(e.dim()));
		entries.add(e);
		setDirty();
	}

	/** 最後に建てた同名のマップ。 */
	public Entry find(String name) {
		for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).name().equals(name)) return entries.get(i);
		return null;
	}

	/** pos を含むマップ（新しく建てたものを優先）。 */
	public Entry at(String dimension, BlockPos pos) {
		for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).contains(dimension, pos)) return entries.get(i);
		return null;
	}

	public List<Entry> all() { return List.copyOf(entries); }
}
