package dev.meiwaku.extra.elevator;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import dev.meiwaku.extra.block.ElevatorPanelBlock;
import dev.meiwaku.extra.service.Ticker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * エレベーター。同じ x,z 列に縦に並んだ elevator_panel が 1 基（各階の panel が乗り場）。
 * panel の正面 2×2×3（前方 1〜2 ブロック × 横 0〜1（panel の向きに対し時計回り側）× 足元 y〜y+3）がかご。
 * かご内の実体（プレイヤー・NPC・カートなど）を毎 tick 少しずつ上下に運ぶ。
 * 途中の階の床（かごのセルの真下 FLOOR_THICK 層）は通過する間だけ一時的に消す（終わったら元に戻す）。
 */
public final class ElevatorService {
	public static final int FLOOR_THICK = 2;
	private static final double CAR_HEIGHT = 3.0;
	private static final double BODY_HEIGHT = 2.2;

	private record Key(ResourceKey<Level> dim, int x, int z) {}

	private static final class Car {
		final ServerLevel level; final int x, z; final Direction facing;
		int[] floors;
		int parked;                 // 止まっている階の index
		ElevatorPlan.Timeline tl;   // 運行中なら非 null
		long t0;                    // 運行開始の server tick
		double lastY;
		UUID actor;
		boolean all;
		int arrivals;
		final Map<UUID, Double> offsets = new HashMap<>();
		final Map<BlockPos, BlockState> opened = new HashMap<>();
		Car(ServerLevel level, int x, int z, Direction facing) { this.level = level; this.x = x; this.z = z; this.facing = facing; }
	}

	private static final Map<Key, Car> CARS = new HashMap<>();

	// ---------------------------------------------------------------- 幾何
	/** かごのセル（x,z）4 つ。 */
	public static int[][] cells(int px, int pz, Direction facing) {
		Direction side = facing.getClockWise();
		int[][] out = new int[4][];
		int i = 0;
		for (int d = 1; d <= 2; d++) {
			for (int s = 0; s <= 1; s++) {
				out[i++] = new int[] {px + facing.getStepX() * d + side.getStepX() * s, pz + facing.getStepZ() * d + side.getStepZ() * s};
			}
		}
		return out;
	}

	private static AABB carBox(Car c, double y) { return carBox(c, y, 0.0); }

	/** pad: 走行中のクライアントの遅れ分（速いほど大きく）。 */
	private static AABB carBox(Car c, double y, double pad) {
		int[][] cs = cells(c.x, c.z, c.facing);
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		for (int[] v : cs) { minX = Math.min(minX, v[0]); maxX = Math.max(maxX, v[0]); minZ = Math.min(minZ, v[1]); maxZ = Math.max(maxZ, v[1]); }
		return new AABB(minX, y - 0.6 - pad, minZ, maxX + 1, y + CAR_HEIGHT + 0.2 + pad, maxZ + 1);
	}

	private static Vec3 carCenter(Car c, double y) {
		int[][] cs = cells(c.x, c.z, c.facing);
		double sx = 0, sz = 0;
		for (int[] v : cs) { sx += v[0] + 0.5; sz += v[1] + 0.5; }
		return new Vec3(sx / 4.0, y + 1.0, sz / 4.0);
	}

	/** 列の中の elevator_panel の y 座標（昇順）。 */
	static int[] scan(ServerLevel level, int x, int z) {
		List<Integer> ys = new ArrayList<>();
		BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
		for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
			mp.set(x, y, z);
			if (!level.hasChunkAt(mp)) continue;
			if (level.getBlockState(mp).getBlock() instanceof ElevatorPanelBlock) ys.add(y);
		}
		return ElevatorPlan.floors(ys);
	}

	// ---------------------------------------------------------------- 操作
	/** 操作盤を右クリックした。しゃがみなら全階押し。 */
	public static void press(ServerLevel level, BlockPos panelPos, BlockState state, ServerPlayer p) {
		Direction facing = state.getValue(ElevatorPanelBlock.FACING);
		int[] floors = scan(level, panelPos.getX(), panelPos.getZ());
		int clicked = ElevatorPlan.indexOf(floors, panelPos.getY());
		if (floors.length < 2 || clicked < 0) {
			p.sendSystemMessage(Component.translatable("meiwaku.extra.elevator.single"), true);
			return;
		}
		Key key = new Key(level.dimension(), panelPos.getX(), panelPos.getZ());
		Car car = CARS.get(key);
		if (car == null) {
			car = new Car(level, panelPos.getX(), panelPos.getZ(), facing);
			car.parked = clicked;
			CARS.put(key, car);
		}
		car.floors = floors;
		if (car.parked >= floors.length) car.parked = floors.length - 1;
		if (car.tl != null) {
			p.sendSystemMessage(Component.translatable("meiwaku.extra.elevator.moving"), true);
			return;
		}
		List<Integer> stops;
		if (p.isSecondaryUseActive()) {
			stops = ElevatorPlan.allFloorsStops(floors.length, car.parked);
			car.all = true;
			Fx.prank(level, PrankType.ELEVATOR_ALL_FLOORS, Vec3.atCenterOf(panelPos), p.getUUID(), null, 1.0F, floors.length + "階");
			p.sendSystemMessage(Component.translatable("meiwaku.extra.elevator.all"), true);
		} else if (clicked != car.parked) {
			stops = List.of(clicked);
			car.all = false;
			p.sendSystemMessage(Component.literal((clicked + 1) + "階にかごを呼んだ"), true);
		} else {
			int next = ElevatorPlan.nextIndex(floors.length, car.parked);
			stops = List.of(next);
			car.all = false;
			p.sendSystemMessage(Component.literal((next + 1) + "階へ"), true);
		}
		if (stops.isEmpty()) return;
		car.tl = ElevatorPlan.build(floors, car.parked, stops, ElevatorPlan.DWELL_TICKS);
		car.t0 = level.getServer().getTickCount();
		car.lastY = floors[car.parked];
		car.actor = p.getUUID();
		car.arrivals = 0;
		car.offsets.clear();
		Vec3 c = carCenter(car, car.lastY);
		Fx.sound(level, c, ExtraSounds.DOOR, 1.0F, 1.0F);
	}

	// ---------------------------------------------------------------- 毎 tick
	public static void tick(MinecraftServer server) {
		if (CARS.isEmpty()) return;
		long now = server.getTickCount();
		for (Car c : CARS.values()) {
			if (c.tl == null) continue;
			try { step(server, c, (int) (now - c.t0)); } catch (RuntimeException ex) {
				dev.meiwaku.core.Meiwaku.LOG.error("elevator tick failed", ex);
				finish(c, false);
			}
		}
	}

	private static void step(MinecraftServer server, Car c, int t) {
		ElevatorPlan.Timeline tl = c.tl;
		for (int i = 0; i < tl.stops.size(); i++) {
			ElevatorPlan.Stop s = tl.stops.get(i);
			if (t == s.arriveTick()) arrive(server, c, s);
			if (t == s.departTick() && i < tl.stops.size() - 1) {
				Fx.sound(c.level, carCenter(c, tl.floors[s.floorIdx()]), ExtraSounds.DOOR, 1.0F, 0.9F);
			}
		}
		if (tl.done(t)) { finish(c, true); return; }

		double y = tl.yAt(t);
		if (tl.moving(t)) {
			carry(c, y, tl.legFromAt(t), tl.legToAt(t));
		} else {
			c.offsets.clear();
			closeRows(c);
		}
		c.lastY = y;
	}

	/** かご内の実体を dy だけ動かし、通過する階の床を空ける。 */
	private static void carry(Car c, double y, double legFrom, double legTo) {
		double dy = y - c.lastY;
		List<Entity> riders = new ArrayList<>();
		for (Entity e : c.level.getEntities((Entity) null, carBox(c, c.lastY, Math.abs(dy) * 3.0), x -> x.isAlive() && !x.isSpectator() && !x.isPassenger() && !(x instanceof net.minecraft.world.entity.projectile.Projectile))) {
			riders.add(e);
		}
		if (riders.isEmpty()) closeRows(c); else updateRows(c, y, legFrom, legTo, Math.max(0.35, Math.abs(dy) * 3.0));
		Set<UUID> seen = new HashSet<>();
		for (Entity e : riders) {
			seen.add(e.getUUID());
			if (e instanceof ServerPlayer p) {
				p.setDeltaMovement(0.0, dy, 0.0);
				p.hurtMarked = true;
				p.resetFallDistance();
			} else {
				double off = c.offsets.computeIfAbsent(e.getUUID(), k -> e.getY() - c.lastY);
				e.setPos(e.getX(), y + off, e.getZ());
				e.setDeltaMovement(Vec3.ZERO);
				e.resetFallDistance();
				e.setOnGround(true);
			}
		}
		c.offsets.keySet().retainAll(seen);
	}

	/**
	 * 通過する階の床の開閉（進行方向ごと）。m はクライアントの遅れ分の余裕（速いほど大きい）。
	 * 上り: 出発階より上〜到着階までの床。実体の頭がその層に近づいたら空け、足が完全に越えたら戻す。
	 * 下り: 到着階より上〜出発階までの床（出発階の床は立っている足元なので、動き出したら空ける）。到着階の床は着地用なので触らない。
	 */
	private static void updateRows(Car c, double carY, double legFrom, double legTo, double m) {
		boolean up = legTo > legFrom;
		int[][] cs = cells(c.x, c.z, c.facing);
		for (int fy : c.floors) {
			boolean qualifies = up ? (fy > legFrom + 0.01 && fy <= legTo + 0.01) : (fy <= legFrom + 0.01 && fy > legTo + 0.01);
			boolean open = qualifies;
			if (open) {
				boolean nearTop = up ? fy > carY - m : carY < fy + m;
				boolean headNear = up ? fy - FLOOR_THICK < carY + BODY_HEIGHT + m : carY + BODY_HEIGHT + m > fy - FLOOR_THICK;
				open = nearTop && headNear;
			}
			setRow(c, cs, fy, open);
		}
	}

	private static void closeRows(Car c) {
		if (c.opened.isEmpty()) return;
		restoreAll(c);
	}

	private static void setRow(Car c, int[][] cs, int fy, boolean open) {
		for (int[] v : cs) {
			for (int l = 1; l <= FLOOR_THICK; l++) {
				BlockPos pos = new BlockPos(v[0], fy - l, v[1]);
				if (open) {
					BlockState st = c.level.getBlockState(pos);
					if (!st.isAir() && !c.opened.containsKey(pos)) {
						c.opened.put(pos, st);
						c.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
					}
				} else {
					BlockState orig = c.opened.remove(pos);
					if (orig != null) c.level.setBlock(pos, orig, 18);
				}
			}
		}
	}

	private static void arrive(MinecraftServer server, Car c, ElevatorPlan.Stop s) {
		double y = c.tl.floors[s.floorIdx()];
		Vec3 at = carCenter(c, y);
		Fx.sound(c.level, at, ExtraSounds.PON, 1.5F, 1.0F);
		Ticker.later(server, 8, () -> Fx.sound(c.level, at, ExtraSounds.DOOR, 1.0F, 1.1F));
		c.arrivals++;
		ServerPlayer actor = c.actor != null ? server.getPlayerList().getPlayer(c.actor) : null;
		for (Entity e : c.level.getEntities((Entity) null, carBox(c, y), x -> x.isAlive())) {
			if (e instanceof ServerPlayer p) {
				p.sendSystemMessage(Component.literal((s.floorIdx() + 1) + "階です"), true);
			} else if (c.all && c.arrivals >= 2 && e instanceof MeiwakuNpc npc) {
				npc.react(Reaction.ANGRY, actor != null ? actor : e);
			}
		}
	}

	private static void finish(Car c, boolean normal) {
		if (c.tl != null && !c.tl.stops.isEmpty()) c.parked = c.tl.stops.get(c.tl.stops.size() - 1).floorIdx();
		c.tl = null;
		c.all = false;
		c.offsets.clear();
		restoreAll(c);
		if (normal) Fx.sound(c.level, carCenter(c, c.floors[Math.min(c.parked, c.floors.length - 1)]), ExtraSounds.DOOR, 1.0F, 0.9F);
	}

	private static void restoreAll(Car c) {
		for (Iterator<Map.Entry<BlockPos, BlockState>> it = c.opened.entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, BlockState> en = it.next();
			c.level.setBlock(en.getKey(), en.getValue(), 18);
			it.remove();
		}
	}

	/** サーバー停止時: 空けたままの床を元に戻す。 */
	public static void clear() {
		for (Car c : CARS.values()) {
			try { restoreAll(c); } catch (RuntimeException ignored) {}
		}
		CARS.clear();
	}

	private ElevatorService() {}
}
