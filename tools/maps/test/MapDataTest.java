import dev.meiwaku.maps.data.MapData;
import dev.meiwaku.maps.data.TownData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * MapData の自己テスト（純 Java）。gen.py の出力を読み、ブロック数・マーカー数が manifest と一致するか、
 * 回転で facing が正しく回るか、街の配置が道路の広場に合っているかを確かめる。
 * 実行: tools/maps/test/run.sh
 */
public class MapDataTest {
	static int fails = 0, checks = 0;

	static void check(boolean ok, String msg) {
		checks++;
		if (!ok) { fails++; System.out.println("FAIL: " + msg); }
	}

	static final String[] NAMES = {"mall", "furniture", "road", "office", "staffroom", "convenience", "family_restaurant", "library", "school", "station", "park", "arcade", "cinema", "road2", "road3", "home", "house1", "house2", "house3"};
	static final Set<String> PROPS = Set.of("product_shelf", "chair", "office_chair", "sofa", "school_chair", "office_desk", "teacher_desk",
		"cash_register", "copy_machine", "cola_bottle", "whoopee_cushion", "banana_peel", "toy_spider",
		"auto_door", "drink_bar", "call_button", "hot_snack_case", "ufo_catcher", "punching_machine", "medal_pusher", "movie_seat", "movie_screen",
		"ticket_gate", "vault_box", "gym_mat", "fountain_core", "noise_meter", "train_rail_marker", "upload_pc");
	static final Set<String> FACING_PROPS = Set.of("product_shelf", "chair", "office_chair", "sofa", "school_chair", "office_desk", "teacher_desk",
		"cash_register", "copy_machine", "auto_door", "drink_bar", "hot_snack_case", "ufo_catcher", "punching_machine", "medal_pusher", "movie_seat", "movie_screen", "ticket_gate", "noise_meter", "upload_pc");
	static final Set<String> PRODUCTS = Set.of("snack", "drink", "cola", "toy", "toilet_paper", "veggie", "appliance", "empty");
	static final Set<String> SEATS = Set.of("chair", "office_chair", "sofa", "school_chair", "movie_seat");
	static final List<String> DIRS = List.of("north", "east", "south", "west");
	static final int[][] VEC = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
	static final Set<String> ROLES = new HashSet<>();

	public static void main(String[] args) throws Exception {
		Path manifest = Path.of(args[0]);
		for (var r : dev.meiwaku.core.npc.NpcRole.values()) ROLES.add(r.name());
		Map<String, MapData> maps = new LinkedHashMap<>();
		for (String n : NAMES) maps.put(n, MapData.readResource(n));

		// ---- 1. manifest との一致（ブロック数・マーカー数）----
		Map<String, List<String[]>> man = new HashMap<>();
		for (String line : Files.readAllLines(manifest)) {
			String[] t = line.split(" ");
			man.computeIfAbsent(t[0], k -> new ArrayList<>()).add(t);
		}
		for (String n : NAMES) {
			MapData m = maps.get(n);
			Map<String, Integer> markers = m.markerCounts();
			Map<String, Integer> roles = new TreeMap<>();
			for (MapData.Marker k : m.markers("npc")) {
				roles.merge(k.str(), 1, Integer::sum);
				check(ROLES.contains(k.str()), n + " NpcRole に無い役 " + k.str());
				check(k.v().length == 4 && k.v()[3] > 0, n + " npc の homeRadius");
			}
			Map<String, Integer> blocks = new TreeMap<>();
			for (short c : m.cells) {
				if (c == 0) continue;
				String id = MapData.parseState(m.palette.get(c & 0xFFFF).state()).id();
				blocks.merge(id, 1, Integer::sum);
			}
			int expMarkers = 0;
			for (String[] t : man.get(n)) {
				switch (t[1]) {
					case "size" -> check(m.w == Integer.parseInt(t[2]) && m.h == Integer.parseInt(t[3]) && m.d == Integer.parseInt(t[4]), n + " size");
					case "palette" -> check(m.palette.size() == Integer.parseInt(t[2]), n + " palette " + m.palette.size() + " vs " + t[2]);
					case "nonair" -> check(m.countNonAir() == Integer.parseInt(t[2]), n + " nonair " + m.countNonAir() + " vs " + t[2]);
					case "marker" -> { check(markers.getOrDefault(t[2], 0) == Integer.parseInt(t[3]), n + " marker " + t[2]); expMarkers += Integer.parseInt(t[3]); }
					case "role" -> check(roles.getOrDefault(t[2], 0) == Integer.parseInt(t[3]), n + " role " + t[2]);
					case "block" -> check(blocks.getOrDefault(t[2], 0) == Integer.parseInt(t[3]), n + " block " + t[2] + " " + blocks.get(t[2]) + " vs " + t[3]);
					default -> {}
				}
			}
			check(m.markers.size() == expMarkers, n + " marker total " + m.markers.size() + " vs " + expMarkers);
			int nb = 0;
			for (String[] t : man.get(n)) if (t[1].equals("block")) nb++;
			check(blocks.size() == nb, n + " block kinds " + blocks.size() + " vs " + nb);
			System.out.printf("%-10s %3dx%2dx%3d nonair=%6d palette=%3d markers=%s roles=%s%n", n, m.w, m.h, m.d, m.countNonAir(), m.palette.size(), markers, roles);
		}

		// ---- 2. パレットの契約チェック ----
		for (String n : NAMES) {
			MapData m = maps.get(n);
			boolean usesSeat = false;
			for (MapData.Entry e : m.palette) {
				MapData.Parsed p = MapData.parseState(e.state());
				if (p.id().startsWith("meiwaku:")) {
					String name = p.id().substring(8);
					check(PROPS.contains(name), n + " 知らない props ブロック " + name);
					check(!e.fallback().isEmpty() && e.fallback().startsWith("minecraft:"), n + " 代わりのバニラが無い " + name);
					if (FACING_PROPS.contains(name)) check(DIRS.contains(p.props().get("facing")), n + " facing が無い/不正 " + e.state());
					if (name.equals("product_shelf")) check(PRODUCTS.contains(p.props().get("product")), n + " product が不正 " + e.state());
					if (SEATS.contains(name)) usesSeat = true;
				} else {
					check(e.fallback().isEmpty(), n + " バニラに fallback は不要 " + e.state());
				}
			}
			// 椅子っぽいバニラの階段は seats タグ（#minecraft:stairs）に入るので OK。props の椅子は上の SEATS のみ。
			if (Set.of("mall", "furniture", "office", "staffroom", "family_restaurant", "library", "school", "station", "park", "arcade", "cinema").contains(n)) check(usesSeat, n + " に椅子が無い");
		}

		// ---- 3. 回転：facing と座標が一致して回るか ----
		check(MapData.rotateState("meiwaku:chair[facing=north]", 1).equals("meiwaku:chair[facing=east]"), "rotateState chair 1");
		check(MapData.rotateState("meiwaku:chair[facing=west]", 1).equals("meiwaku:chair[facing=north]"), "rotateState chair west");
		check(MapData.rotateState("meiwaku:product_shelf[facing=south,product=cola]", 2).equals("meiwaku:product_shelf[facing=north,product=cola]"), "rotateState shelf 2");
		check(MapData.rotateState("meiwaku:sofa[facing=east]", 3).equals("meiwaku:sofa[facing=north]"), "rotateState sofa 3");
		check(MapData.rotateState("minecraft:oak_stairs[facing=north,half=bottom]", 1).equals("minecraft:oak_stairs[facing=east,half=bottom]"), "rotateState stairs");
		check(MapData.rotateState("minecraft:glass_pane[east=true,west=true]", 1).equals("minecraft:glass_pane[south=true,north=true]") || MapData.rotateState("minecraft:glass_pane[east=true,west=true]", 1).equals("minecraft:glass_pane[north=true,south=true]"), "rotateState pane");
		check(MapData.rotateState("minecraft:quartz_pillar[axis=y]", 1).equals("minecraft:quartz_pillar[axis=y]"), "rotateState axis y");
		check(MapData.rotateState("minecraft:oak_log[axis=x]", 1).equals("minecraft:oak_log[axis=z]"), "rotateState axis x");
		check(MapData.rotateState("minecraft:stone", 1).equals("minecraft:stone"), "rotateState no props");
		check(MapData.rotateState("minecraft:oak_stairs[facing=north,half=bottom]", 4).equals("minecraft:oak_stairs[facing=north,half=bottom]"), "rotate 4 = id");
		for (int k = 0; k < 4; k++) {
			for (String n : NAMES) {
				MapData m = maps.get(n);
				MapData.Xform x = MapData.place(m, k, 1000, 64, -500);
				int[] a = x.cell(m.anchorX, m.anchorZ);
				check(a[0] == 1000 && a[1] == -500 && x.y(m.anchorY) == 64, n + " anchor が足元に来る k=" + k);
				int bad = 0, seen = 0;
				Set<Long> cellsSeen = new HashSet<>();
				for (int y = 0; y < m.h; y++) for (int z = 0; z < m.d; z++) for (int xx = 0; xx < m.w; xx++) {
					int id = m.paletteId(xx, y, z);
					if (id == 0) continue;
					MapData.Parsed p = MapData.parseState(m.palette.get(id).state());
					String f = p.props().get("facing");
					if (f == null) continue;
					int fi = DIRS.indexOf(f);
					if (fi < 0) continue;   // barrel の facing=up など
					seen++;
					int[] w0 = x.cell(xx, z);
					int[] w1 = x.cell(xx + VEC[fi][0], z + VEC[fi][1]);
					String rotated = MapData.parseState(MapData.rotateState(m.palette.get(id).state(), x.quarterTurns())).props().get("facing");
					int ri = DIRS.indexOf(rotated);
					if (w1[0] - w0[0] != VEC[ri][0] || w1[1] - w0[1] != VEC[ri][1]) bad++;
				}
				check(bad == 0, n + " facing の回転が座標と合わない k=" + k + " bad=" + bad + "/" + seen);
				// 全セルが重複なく写る（回転が全単射）
				if (k == 1 || k == 3) {
					for (int zz = 0; zz < m.d; zz++) for (int xx = 0; xx < m.w; xx++) {
						int[] c = x.cell(xx, zz);
						cellsSeen.add(((long) c[0] << 32) ^ (c[1] & 0xFFFFFFFFL));
					}
					check(cellsSeen.size() == m.w * m.d, n + " 回転が全単射でない k=" + k);
				}
				// マーカーが範囲内（回転後の外接箱）
				int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
				for (int zz : new int[] {0, m.d - 1}) for (int xx : new int[] {0, m.w - 1}) {
					int[] c = x.cell(xx, zz);
					minX = Math.min(minX, c[0]); maxX = Math.max(maxX, c[0]); minZ = Math.min(minZ, c[1]); maxZ = Math.max(maxZ, c[1]);
				}
				boolean swapped = k % 2 == 1;
				check(maxX - minX + 1 == (swapped ? m.d : m.w) && maxZ - minZ + 1 == (swapped ? m.w : m.d), n + " 回転後の大きさ k=" + k);
				for (MapData.Marker mk : m.markers) {
					if (mk.type().equals("npc") || mk.type().equals("cart") || mk.type().equals("exit") || mk.type().equals("spawn")) {
						int[] c = x.cell(mk.v()[0], mk.v()[2]);
						check(c[0] >= minX && c[0] <= maxX && c[1] >= minZ && c[1] <= maxZ, n + " マーカーが範囲外 " + mk.type());
						double[] pt = x.point(mk.v()[0] + 0.5, mk.v()[2] + 0.5);
						check(Math.floor(pt[0]) == c[0] && Math.floor(pt[1]) == c[1], n + " point と cell が違う");
					}
				}
			}
		}
		// 向き→回転数
		check(MapData.turnsForDirection("north") == 0 && MapData.turnsForDirection("east") == 1 && MapData.turnsForDirection("south") == 2 && MapData.turnsForDirection("west") == 3, "turnsForDirection");
		// 北向きのマップを東向きのプレイヤーに合わせる: ローカルの「北」(−z)が東(+x)へ
		{
			int[] a = MapData.rotateCell(1, 0, -1);   // 北隣のセル(0,-1)は時計回り90°で東隣(0,0)→ x'=-(-1)-1=0, z'=0
			check(a[0] == 0 && a[1] == 0, "rotateCell 北隣→回転後");
			MapData.Xform x = new MapData.Xform(1, 0, 0, 0);
			double[] p0 = x.point(0.5, 0.5), p1 = x.point(0.5, -0.5);
			check(p1[0] - p0[0] > 0.9 && Math.abs(p1[1] - p0[1]) < 1e-9, "ローカル北(-z)が東(+x)に向く");
		}

		// ---- 4. 街の配置 ----
		TownData town = TownData.readResource();
		check(town.anchorMap.equals("road"), "town anchor");
		Set<String> inTown = new HashSet<>();
		for (TownData.Item it : town.items) inTown.add(it.map());
		check(inTown.equals(new HashSet<>(Arrays.asList(NAMES))), "town に全マップある");
		List<int[]> gapsN = town.gapsNorth, gapsS = town.gapsSouth;
		for (int k = 0; k < 4; k++) {
			MapData road = maps.get(town.anchorMap);
			MapData.Xform T = MapData.place(road, k, 200, 70, 300);
			for (TownData.Item it : town.items) {
				MapData m = maps.get(it.map());
				MapData.Xform X = it.xform().then(T);
				// 建物の exit（入口の外）は、道路の広場（北は z=-1、南は z=40 の行）に隣接し、広場のx範囲に収まる
				if (!it.map().startsWith("road")) {
					MapData.Marker ex = m.markers("exit").get(0);
					// 街座標（回転前）で判定するため T なしの変換を使う
					int[] t = it.xform().cell(ex.v()[0], ex.v()[2]);
					boolean inGap = false;
					boolean north = t[1] == -1;
					for (int[] g : (north ? gapsN : gapsS)) if (t[0] >= g[0] && t[0] <= g[1]) inGap = true;
					check(inGap, it.map() + " の入口が道路の広場に合う x=" + t[0]);
					check(t[1] == -1 || t[1] == 40, it.map() + " の入口が道路に隣接 z=" + t[1]);
				}
			}
		}
		// 街の合成: 建物どうしが重ならない（外接箱）
		List<int[]> boxes = new ArrayList<>();
		for (TownData.Item it : town.items) {
			MapData m = maps.get(it.map());
			MapData.Xform x = it.xform();
			int[] a = x.cell(0, 0), b = x.cell(m.w - 1, m.d - 1);
			boxes.add(new int[] {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1])});
		}
		for (int i = 0; i < boxes.size(); i++) for (int j = i + 1; j < boxes.size(); j++) {
			int[] p = boxes.get(i), q = boxes.get(j);
			boolean overlap = p[0] <= q[2] && q[0] <= p[2] && p[1] <= q[3] && q[1] <= p[3];
			check(!overlap, "街で重なっている " + town.items.get(i).map() + " と " + town.items.get(j).map());
		}

		// 駅: train_rail_marker は index 0..15 が線路に沿って並び、7・8 番が駅の中央付近
		{
			MapData st = maps.get("station");
			List<MapData.Marker> tr = st.markers("train_rail");
			check(tr.size() == 16, "station に train_rail 16個");
			int[] xs = new int[16];
			for (MapData.Marker mk : tr) xs[mk.v()[0]] = mk.v()[1];
			boolean mono = true;
			for (int i = 1; i < 16; i++) if (xs[i] <= xs[i - 1]) mono = false;
			check(mono, "train_rail の index が x 方向に増える");
			check(Math.abs((xs[7] + xs[8]) / 2.0 - (st.w - 1) / 2.0) <= 3, "停止点（7・8番の間）が駅の中央");
		}
		// 校舎: school の東の開口と staffroom の西の開口が、街で同じ高さ・同じ位置につながる
		{
			TownData.Item sc = null, sf = null;
			for (TownData.Item it : town.items) { if (it.map().equals("school")) sc = it; if (it.map().equals("staffroom")) sf = it; }
			MapData msc = maps.get("school"), msf = maps.get("staffroom");
			int[] a = sc.xform().cell(msc.w - 1, 16), b = sf.xform().cell(0, 24);
			check(a[1] >= b[1] - 2 && a[1] <= b[1] + 2, "school と staffroom の廊下の z が合う " + a[1] + " vs " + b[1]);
			check(Math.abs(a[0] - b[0]) <= 2, "school と staffroom が隣り合う " + a[0] + " vs " + b[0]);
			boolean open = true;
			for (int z = 14; z <= 18; z++) if (msc.paletteId(msc.w - 1, 1, z) != 0) open = false;
			check(open, "school の東の壁に開口がある");
			boolean open2 = true;
			for (int z = 22; z <= 26; z++) if (msf.paletteId(1, 1, z) != 0) open2 = false;
			check(open2, "staffroom の西の壁に開口がある");
		}
		System.out.println("checks=" + checks + " fails=" + fails);
		if (fails > 0) System.exit(1);
	}
}
