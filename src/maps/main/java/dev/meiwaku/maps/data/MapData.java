package dev.meiwaku.maps.data;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * 街マップのデータ（.mwmap）。Minecraft 非依存の純 Java。
 * ローカル座標: x=東, y=上, z=南（入口は z が大きい側）。インデックスは (y*D+z)*W+x。
 */
public final class MapData {
	public static final int MAGIC = 0x4D574D50;

	/** パレット1件。state は "ns:name[k=v,...]"、fallback は props のブロックが無いときの代わり（無ければ空）。 */
	public record Entry(String state, String fallback) {}

	/** マーカー。type は npc / cart / car_lane / exit / spawn / bounds。 */
	public record Marker(String type, String str, int[] v) {}

	public final String name;
	public final int w, h, d;
	public final int anchorX, anchorY, anchorZ;
	public final List<Entry> palette;
	public final List<Marker> markers;
	/** 並び順は (y*D+z)*W+x、値はパレット番号。 */
	public final short[] cells;

	private MapData(String name, int w, int h, int d, int ax, int ay, int az, List<Entry> palette, List<Marker> markers, short[] cells) {
		this.name = name; this.w = w; this.h = h; this.d = d;
		this.anchorX = ax; this.anchorY = ay; this.anchorZ = az;
		this.palette = palette; this.markers = markers; this.cells = cells;
	}

	public static MapData read(InputStream raw) throws IOException {
		try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(raw)))) {
			if (in.readInt() != MAGIC) throw new IOException("mwmap の magic が違う");
			int ver = in.readUnsignedShort();
			if (ver != 1) throw new IOException("未対応の mwmap バージョン " + ver);
			String name = in.readUTF();
			int w = in.readInt(), h = in.readInt(), d = in.readInt();
			int ax = in.readInt(), ay = in.readInt(), az = in.readInt();
			int pn = in.readInt();
			List<Entry> pal = new ArrayList<>(pn);
			for (int i = 0; i < pn; i++) pal.add(new Entry(in.readUTF(), in.readUTF()));
			int mn = in.readInt();
			List<Marker> ms = new ArrayList<>(mn);
			for (int i = 0; i < mn; i++) {
				String t = in.readUTF();
				String s = in.readUTF();
				int[] v = new int[in.readInt()];
				for (int k = 0; k < v.length; k++) v[k] = in.readInt();
				ms.add(new Marker(t, s, v));
			}
			int rn = in.readInt();
			short[] cells = new short[w * h * d];
			int pos = 0;
			for (int i = 0; i < rn; i++) {
				int len = in.readInt();
				short id = (short) in.readUnsignedShort();
				if (pos + len > cells.length) throw new IOException("RLE がはみ出している");
				java.util.Arrays.fill(cells, pos, pos + len, id);
				pos += len;
			}
			if (pos != cells.length) throw new IOException("RLE の長さが合わない " + pos + "/" + cells.length);
			return new MapData(name, w, h, d, ax, ay, az, List.copyOf(pal), List.copyOf(ms), cells);
		}
	}

	public static MapData readResource(String name) throws IOException {
		String path = "/data/meiwaku/maps/" + name + ".mwmap";
		try (InputStream in = MapData.class.getResourceAsStream(path)) {
			if (in == null) throw new IOException("マップデータが無い: " + path);
			return read(in);
		}
	}

	public int index(int x, int y, int z) { return (y * d + z) * w + x; }

	public int paletteId(int x, int y, int z) { return cells[index(x, y, z)] & 0xFFFF; }

	public Entry at(int x, int y, int z) { return palette.get(paletteId(x, y, z)); }

	/** 空気以外のセル数（空気はパレット0番）。 */
	public int countNonAir() {
		int n = 0;
		for (short c : cells) if (c != 0) n++;
		return n;
	}

	public Map<String, Integer> markerCounts() {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (Marker k : markers) m.merge(k.type, 1, Integer::sum);
		return m;
	}

	public List<Marker> markers(String type) {
		List<Marker> r = new ArrayList<>();
		for (Marker k : markers) if (k.type.equals(type)) r.add(k);
		return r;
	}

	// ------------------------------------------------------------------ 回転
	/** 90°時計回りの回数（北が上の地図で、ローカル北をワールドの向きに合わせる）。0=北 1=東 2=南 3=西。 */
	public static int turnsForDirection(String dir) {
		return switch (dir) {
			case "north" -> 0;
			case "east" -> 1;
			case "south" -> 2;
			case "west" -> 3;
			default -> throw new IllegalArgumentException(dir);
		};
	}

	/** セル(x,z)を原点まわりに k 回（90°時計回り）回す。上から見て北(-z)→東(+x)。 */
	public static int[] rotateCell(int k, int x, int z) {
		k = ((k % 4) + 4) % 4;
		for (int i = 0; i < k; i++) {
			int nx = -z - 1, nz = x;
			x = nx; z = nz;
		}
		return new int[] {x, z};
	}

	/** 平行移動つきの変換（ローカルセル → ワールドセル）。 */
	public record Xform(int turns, int dx, int dy, int dz) {
		public int[] cell(int x, int z) {
			int[] r = rotateCell(turns, x, z);
			return new int[] {r[0] + dx, r[1] + dz};
		}

		/** 中心座標（セル中心 x+0.5）を回す。戻りは {X, Z}（ワールドの実数座標）。 */
		public double[] point(double x, double z) {
			double px = x, pz = z;
			for (int i = 0; i < ((turns % 4) + 4) % 4; i++) {
				double nx = -pz, nz = px;
				px = nx; pz = nz;
			}
			return new double[] {px + dx, pz + dz};
		}

		public int y(int ly) { return ly + dy; }

		/** 自分のあと outer をかける（このマップ→街→ワールド）。 */
		public Xform then(Xform outer) {
			// 原点が (0,0) でない平行移動を含むので、原点のセルの行き先から作る
			int[] o = cell(0, 0);
			int[] oo = outer.cell(o[0], o[1]);
			int t = ((turns + outer.turns) % 4 + 4) % 4;
			// 合成後の回転で (0,0) がどこに行くか
			int[] r0 = rotateCell(t, 0, 0);
			return new Xform(t, oo[0] - r0[0], dy + outer.dy, oo[1] - r0[1]);
		}

		/** 回転の回数。 */
		public int quarterTurns() { return ((turns % 4) + 4) % 4; }
	}

	/** anchor のセルが (px,py,pz) に来るよう、k 回転で配置する変換。py は anchor の y が来る高さ。 */
	public static Xform place(MapData m, int turns, int px, int py, int pz) {
		int[] r = rotateCell(turns, m.anchorX, m.anchorZ);
		return new Xform(turns, px - r[0], py - m.anchorY, pz - r[1]);
	}

	// ------------------------------------------------------------------ ブロック状態の回転
	private static final String[] DIR4 = {"north", "east", "south", "west"};

	private static int dirIndex(String s) {
		for (int i = 0; i < 4; i++) if (DIR4[i].equals(s)) return i;
		return -1;
	}

	/**
	 * "ns:name[k=v,...]" を時計回りに turns 回90°回した文字列にする。
	 * facing(north/east/south/west)・north/east/south/west=（フェンス類）・axis(x/z)・rotation(0-15) を回す。
	 */
	public static String rotateState(String state, int turns) {
		turns = ((turns % 4) + 4) % 4;
		int lb = state.indexOf('[');
		if (turns == 0 || lb < 0) return state;
		String base = state.substring(0, lb);
		String body = state.substring(lb + 1, state.length() - 1);
		if (body.isEmpty()) return state;
		String[] parts = body.split(",");
		Map<String, String> props = new LinkedHashMap<>();
		for (String p : parts) {
			int eq = p.indexOf('=');
			props.put(p.substring(0, eq), p.substring(eq + 1));
		}
		Map<String, String> out = new LinkedHashMap<>();
		Map<String, String> sides = new LinkedHashMap<>();
		for (Map.Entry<String, String> e : props.entrySet()) {
			String k = e.getKey(), v = e.getValue();
			int ki = dirIndex(k);
			if (ki >= 0) {
				// フェンス・ガラス板・壁などの north/east/south/west=値 は、値ごと隣の辺に移す
				sides.put(DIR4[(ki + turns) % 4], v);
				continue;
			}
			switch (k) {
				case "facing" -> {
					int i = dirIndex(v);
					out.put(k, i >= 0 ? DIR4[(i + turns) % 4] : v);
				}
				case "axis" -> out.put(k, turns % 2 == 1 ? (v.equals("x") ? "z" : v.equals("z") ? "x" : v) : v);
				case "rotation" -> {
					String nv = v;
					try { nv = Integer.toString((Integer.parseInt(v) + 4 * turns) % 16); } catch (NumberFormatException ignored) {}
					out.put(k, nv);
				}
				default -> out.put(k, v);
			}
		}
		out.putAll(sides);
		StringBuilder sb = new StringBuilder(base).append('[');
		boolean first = true;
		for (Map.Entry<String, String> e : out.entrySet()) {
			if (!first) sb.append(',');
			sb.append(e.getKey()).append('=').append(e.getValue());
			first = false;
		}
		return sb.append(']').toString();
	}


	// ------------------------------------------------------------------ 状態文字列の分解
	/** "ns:name[k=v,...]" を分解したもの。ns が無ければ minecraft。 */
	public record Parsed(String id, Map<String, String> props) {}

	public static Parsed parseState(String state) {
		int lb = state.indexOf('[');
		String id = lb < 0 ? state : state.substring(0, lb);
		if (id.indexOf(':') < 0) id = "minecraft:" + id;
		Map<String, String> props = new LinkedHashMap<>();
		if (lb >= 0) {
			String body = state.substring(lb + 1, state.length() - 1);
			if (!body.isEmpty()) {
				for (String p : body.split(",")) {
					int eq = p.indexOf('=');
					props.put(p.substring(0, eq), p.substring(eq + 1));
				}
			}
		}
		return new Parsed(id, props);
	}
}
