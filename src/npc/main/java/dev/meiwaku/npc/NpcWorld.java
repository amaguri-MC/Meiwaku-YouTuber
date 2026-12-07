package dev.meiwaku.npc;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.npc.NpcRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** NPC が周りを調べるための道具（ブロック探索・立てる場所探し）。 */
public final class NpcWorld {
	public static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, Meiwaku.id("seats"));

	/** 周りの目的ブロックの一覧（NPC ごとに時々作り直す）。 */
	public static final class Scan {
		public final List<BlockPos> shelves = new ArrayList<>();
		public final List<BlockPos> registers = new ArrayList<>();
		public final List<BlockPos> copiers = new ArrayList<>();
		public final List<BlockPos> officeChairs = new ArrayList<>();
		public final List<BlockPos> schoolSeats = new ArrayList<>();   // school_chair / chair
		public final List<BlockPos> comfySeats = new ArrayList<>();    // sofa・ベッド（家具屋で試す）
		public final List<BlockPos> anySeats = new ArrayList<>();      // meiwaku:seats 全部（movie_seat・ベンチ階段も、タグ経由で入る）
		public final List<BlockPos> counters = new ArrayList<>();      // レジ・ホットスナックケース・ドリンクバー
		public final List<BlockPos> callButtons = new ArrayList<>();   // call_button（ファミレス）
		public final List<BlockPos> machines = new ArrayList<>();      // ufo_catcher・punching_machine・medal_pusher
		public final List<BlockPos> gates = new ArrayList<>();         // ticket_gate
		public final List<BlockPos> doors = new ArrayList<>();         // auto_door
		public final List<BlockPos> fountains = new ArrayList<>();     // fountain_core
		public final List<BlockPos> gymProps = new ArrayList<>();      // vault_box・gym_mat
		public final List<BlockPos> books = new ArrayList<>();         // 本棚（バニラの本棚）
		public final List<BlockPos> movieSeats = new ArrayList<>();    // movie_seat
	}

	private static final int CAP = 48;

	public static Scan scan(Level level, BlockPos center, int radius) {
		Scan s = new Scan();
		int r = Math.min(radius, 20);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = center.getX() - r; x <= center.getX() + r; x++) {
			for (int z = center.getZ() - r; z <= center.getZ() + r; z++) {
				if (!level.isLoaded(p.set(x, center.getY(), z))) continue;
				for (int y = center.getY() - 3; y <= center.getY() + 4; y++) {
					p.set(x, y, z);
					BlockState st = level.getBlockState(p);
					if (st.isAir()) continue;
					classify(st, p, s);
				}
			}
		}
		return s;
	}

	private static void add(List<BlockPos> l, BlockPos p) { if (l.size() < CAP) l.add(p.immutable()); }

	private static void classify(BlockState st, BlockPos p, Scan s) {
		Block b = st.getBlock();
		String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
		boolean mine = BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(Meiwaku.MODID);
		if (mine) {
			switch (path) {
				case "product_shelf" -> add(s.shelves, p);
				case "cash_register" -> { add(s.registers, p); add(s.counters, p); }
				case "hot_snack_case", "drink_bar" -> add(s.counters, p);
				case "call_button" -> add(s.callButtons, p);
				case "ufo_catcher", "punching_machine", "medal_pusher" -> add(s.machines, p);
				case "ticket_gate" -> add(s.gates, p);
				case "auto_door" -> add(s.doors, p);
				case "fountain_core" -> add(s.fountains, p);
				case "vault_box", "gym_mat" -> add(s.gymProps, p);
				case "movie_seat" -> add(s.movieSeats, p);
				case "copy_machine" -> add(s.copiers, p);
				case "office_chair" -> add(s.officeChairs, p);
				case "school_chair", "chair" -> add(s.schoolSeats, p);
				case "sofa" -> add(s.comfySeats, p);
				default -> { }
			}
		}
		if (st.is(BlockTags.BEDS)) add(s.comfySeats, p);
		if (b == net.minecraft.world.level.block.Blocks.BOOKSHELF) add(s.books, p);
		if (st.is(SEATS)) add(s.anySeats, p);
	}

	/** 車線（走っている車の lane）の中心からこの距離以内は「車道」。 */
	public static final double LANE_HALF_WIDTH = 3.0;

	/** pos が車道（近くの車の lane の線分から3ブロック以内）か。 */
	public static boolean onLane(Level level, BlockPos pos) {
		double px = pos.getX() + 0.5, pz = pos.getZ() + 0.5;
		var box = new net.minecraft.world.phys.AABB(pos).inflate(64.0, 8.0, 64.0);
		for (CarEntity car : level.getEntitiesOfClass(CarEntity.class, box)) {
			List<BlockPos> lane = car.lane();
			int n = lane.size();
			if (n == 0) continue;
			for (int i = 0; i < n; i++) {
				BlockPos a = lane.get(i);
				BlockPos b = lane.get((i + 1) % n);
				if (Math.abs(a.getY() - pos.getY()) > 5 && Math.abs(b.getY() - pos.getY()) > 5) continue;
				if (distToSegment(px, pz, a.getX() + 0.5, a.getZ() + 0.5, b.getX() + 0.5, b.getZ() + 0.5) < LANE_HALF_WIDTH) return true;
			}
		}
		return false;
	}

	static double distToSegment(double px, double pz, double ax, double az, double bx, double bz) {
		double dx = bx - ax, dz = bz - az;
		double len2 = dx * dx + dz * dz;
		double t = len2 < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / len2));
		double cx = ax + dx * t, cz = az + dz * t;
		return Math.sqrt((px - cx) * (px - cx) + (pz - cz) * (pz - cz));
	}

	/** 同じ施設か。両方マップ内なら同じマップ名、どちらかがマップ外なら半径48ブロック以内。 */
	public static boolean sameFacility(Level level, BlockPos a, BlockPos b) {
		dev.meiwaku.core.api.MapApi api = dev.meiwaku.core.api.MapApi.get();
		if (api != null && level instanceof ServerLevel sl) {
			var ma = api.mapAt(sl, a);
			var mb = api.mapAt(sl, b);
			if (ma.isPresent() && mb.isPresent()) return ma.get().equals(mb.get());
		}
		return a.distSqr(b) <= 48.0 * 48.0;
	}

	/** pos の施設に、exclude 以外の生きている警備員がいれば返す（いなければ null）。 */
	public static NpcEntity guardIn(Level level, BlockPos pos, NpcEntity exclude) {
		var box = new net.minecraft.world.phys.AABB(pos).inflate(160.0, 40.0, 160.0);
		for (NpcEntity g : level.getEntitiesOfClass(NpcEntity.class, box)) {
			if (g != exclude && g.role() == NpcRole.SECURITY && !g.isDeadOrDying() && sameFacility(level, pos, g.blockPosition())) return g;
		}
		return null;
	}

	public static boolean passable(Level l, BlockPos p) {
		return l.getBlockState(p).getCollisionShape(l, p).isEmpty();
	}

	/** feet に立てるか（足元と頭上が空き、真下が固い）。 */
	public static boolean standable(Level l, BlockPos feet) {
		BlockPos below = feet.below();
		return passable(l, feet) && passable(l, feet.above())
			&& !l.getBlockState(below).getCollisionShape(l, below).isEmpty()
			&& l.getFluidState(feet).isEmpty();
	}

	/** around の真上 up から真下 down まで見て、最初に立てる場所。無ければ null。 */
	public static BlockPos findStandable(Level l, BlockPos around, int up, int down) {
		for (int dy = up; dy >= -down; dy--) {
			BlockPos p = around.offset(0, dy, 0);
			if (standable(l, p)) return p;
		}
		return null;
	}

	/** 目的ブロックのすぐ隣で立てる場所（棚の正面など）。facing があればそちらを優先。 */
	public static BlockPos frontOf(Level l, BlockPos block, Random rnd) {
		BlockState st = l.getBlockState(block);
		List<Direction> dirs = new ArrayList<>();
		st.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).ifPresent(dirs::add);
		List<Direction> rest = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
		java.util.Collections.shuffle(rest, rnd);
		dirs.addAll(rest);
		for (Direction d : dirs) {
			BlockPos p = block.relative(d);
			BlockPos f = findStandable(l, p, 1, 1);
			if (f != null) return f;
		}
		return null;
	}

	/** 座った後に立つ場所（席の隣）。 */
	public static BlockPos exitNear(Level l, BlockPos seat, Random rnd) {
		List<Direction> rest = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
		java.util.Collections.shuffle(rest, rnd);
		for (int dist = 1; dist <= 2; dist++) {
			for (Direction d : rest) {
				BlockPos f = findStandable(l, seat.relative(d, dist), 1, 1);
				if (f != null) return f;
			}
		}
		return findStandable(l, seat, 2, 1);
	}

	/** home から radius 以内のランダムな立てる場所（最大 tries 回試す）。 */
	public static BlockPos randomStandable(Level l, BlockPos home, int radius, Random rnd, int tries) {
		for (int i = 0; i < tries; i++) {
			double ang = rnd.nextDouble() * Math.PI * 2;
			double dist = 2 + rnd.nextDouble() * Math.max(1, radius - 2);
			int x = home.getX() + (int) Math.round(Math.cos(ang) * dist);
			int z = home.getZ() + (int) Math.round(Math.sin(ang) * dist);
			BlockPos p = findStandable(l, new BlockPos(x, home.getY(), z), 2, 3);
			if (p != null && !onLane(l, p)) return p; // ふだんは車道を歩かない
		}
		return null;
	}

	/** 席に座れる役か、座ってよい場所の一覧（役ごとの好み）。 */
	public static List<BlockPos> seatsFor(NpcRole role, Scan s) {
		return switch (role) {
			case OFFICE_WORKER, BOSS -> s.officeChairs;
			case TEACHER, PRINCIPAL, PE_TEACHER -> s.schoolSeats.isEmpty() ? s.anySeats : s.schoolSeats;
			case SHOPPER, PARK_VISITOR -> s.anySeats;
			case STUDENT -> s.schoolSeats.isEmpty() ? s.anySeats : s.schoolSeats;
			case LIBRARIAN -> s.anySeats;
			default -> List.of();
		};
	}

	private NpcWorld() {}
}
