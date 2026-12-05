package dev.meiwaku.maps.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 街（town）の配置データ。Minecraft 非依存。town.txt の "item &lt;map&gt; &lt;回転&gt; &lt;offX&gt; &lt;offZ&gt;" と "gap N|S x0 x1" を読む。 */
public final class TownData {
	/** 街座標のセル = rotCell(turns, ローカルセル) + (offX, offZ)。 */
	public record Item(String map, int turns, int offX, int offZ) {
		public MapData.Xform xform() { return new MapData.Xform(turns, offX, 0, offZ); }
	}

	/** プレイヤーの足元に来る基準のマップ名（道路）。 */
	public final String anchorMap;
	public final List<Item> items;
	/** 道路の広場（街座標のx範囲 {x0, x1}）。北側・南側。 */
	public final List<int[]> gapsNorth, gapsSouth;

	private TownData(String anchorMap, List<Item> items, List<int[]> gn, List<int[]> gs) {
		this.anchorMap = anchorMap;
		this.items = items;
		this.gapsNorth = gn;
		this.gapsSouth = gs;
	}

	public static TownData read(InputStream raw) throws IOException {
		String anchor = null;
		List<Item> items = new ArrayList<>();
		List<int[]> gn = new ArrayList<>(), gs = new ArrayList<>();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8))) {
			String line;
			while ((line = r.readLine()) != null) {
				line = line.strip();
				if (line.isEmpty() || line.startsWith("#")) continue;
				String[] t = line.split("\\s+");
				if (t[0].equals("anchor")) anchor = t[1];
				else if (t[0].equals("item")) items.add(new Item(t[1], Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4])));
				else if (t[0].equals("gap")) (t[1].equals("N") ? gn : gs).add(new int[] {Integer.parseInt(t[2]), Integer.parseInt(t[3])});
				else throw new IOException("town.txt の不明な行: " + line);
			}
		}
		if (anchor == null) throw new IOException("town.txt に anchor が無い");
		return new TownData(anchor, List.copyOf(items), List.copyOf(gn), List.copyOf(gs));
	}

	public static TownData readResource() throws IOException {
		try (InputStream in = TownData.class.getResourceAsStream("/data/meiwaku/maps/town.txt")) {
			if (in == null) throw new IOException("town.txt が無い");
			return read(in);
		}
	}
}
