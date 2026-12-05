package dev.meiwaku.maps;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.api.NpcApi;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.maps.data.MapData;
import dev.meiwaku.maps.data.TownData;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * マップを少しずつ建てる。1tick あたり {@link #BLOCKS_PER_TICK} ブロックまで。
 * 流れ: チャンクを強制読込 → 地面を作り空気で掃除しつつ建てる → 古いエンティティを消す → NPC・車・カートを出す → 範囲を保存。
 */
final class MapBuilder {
	static final int BLOCKS_PER_TICK = 3000;
	static final int SPAWNS_PER_TICK = 4;
	/** 地面の下に敷く土の層と、頭上を空気で掃除する層。 */
	static final int PAD_BELOW = 3, PAD_ABOVE = 4;

	private static Job current;

	static void reset() { current = null; }

	/** what は mall など5つのマップ名か "town"。建築中なら IllegalStateException。 */
	static void start(ServerPlayer player, String what) throws IOException {
		if (current != null) throw new IllegalStateException("busy");
		ServerLevel level = player.level();
		int turns = MapData.turnsForDirection(dirName(player.getDirection()));
		BlockPos feet = player.blockPosition();
		List<Part> parts = new ArrayList<>();
		if (what.equals("town")) {
			TownData town = TownData.readResource();
			MapData anchorMap = MapData.readResource(town.anchorMap);
			MapData.Xform anchorX = null;
			for (TownData.Item it : town.items) if (it.map().equals(town.anchorMap)) anchorX = it.xform();
			if (anchorX == null) throw new IOException("town.txt に基準のマップが無い");
			// 街座標での基準セル → プレイヤーの足元
			int[] ac = anchorX.cell(anchorMap.anchorX, anchorMap.anchorZ);
			int[] r = MapData.rotateCell(turns, ac[0], ac[1]);
			MapData.Xform outer = new MapData.Xform(turns, feet.getX() - r[0], feet.getY() - anchorMap.anchorY, feet.getZ() - r[1]);
			for (TownData.Item it : town.items) {
				MapData d = it.map().equals(town.anchorMap) ? anchorMap : MapData.readResource(it.map());
				parts.add(new Part(d, it.xform().then(outer)));
			}
		} else {
			MapData d = MapData.readResource(what);
			parts.add(new Part(d, MapData.place(d, turns, feet.getX(), feet.getY(), feet.getZ())));
		}
		for (Part p : parts) {
			if (p.minY - PAD_BELOW < level.getMinY() || p.maxY + PAD_ABOVE > level.getMaxY()) {
				throw new IOException("高さが足りない（Y=" + p.minY + "〜" + p.maxY + "）。もっと低い所か高い所で試して");
			}
		}
		Job job = new Job(level, player.getUUID(), what, parts);
		current = job;
		player.sendSystemMessage(Component.translatable("meiwaku.maps.build.start",
			Component.translatable("meiwaku.maps.name." + what), job.totalCells));
	}

	static void tick(MinecraftServer server) {
		Job j = current;
		if (j == null) return;
		try {
			if (j.tick(server)) current = null;
		} catch (RuntimeException e) {
			Meiwaku.LOG.error("[maps] 建築に失敗", e);
			j.abort(server, e);
			current = null;
		}
	}

	static String dirName(Direction d) {
		return switch (d) {
			case EAST -> "east";
			case SOUTH -> "south";
			case WEST -> "west";
			default -> "north";
		};
	}

	// ---------------------------------------------------------------------------------------------------
	/** 建てる1マップ分（街のときは複数）。 */
	static final class Part {
		final MapData data;
		final MapData.Xform xf;
		final BlockState[] states;
		final int minX, maxX, minZ, maxZ, minY, maxY;
		final long cells;

		Part(MapData data, MapData.Xform xf) {
			this.data = data;
			this.xf = xf;
			this.states = new BlockState[data.palette.size()];
			for (int i = 0; i < states.length; i++) states[i] = BlockResolver.resolve(data.palette.get(i), xf.quarterTurns());
			int[] a = xf.cell(0, 0), b = xf.cell(data.w - 1, data.d - 1);
			this.minX = Math.min(a[0], b[0]); this.maxX = Math.max(a[0], b[0]);
			this.minZ = Math.min(a[1], b[1]); this.maxZ = Math.max(a[1], b[1]);
			this.minY = xf.y(0); this.maxY = xf.y(data.h - 1);
			this.cells = (long) (PAD_BELOW + data.h + PAD_ABOVE) * data.d * data.w;
		}

		BlockPos pos(int lx, int ly, int lz) {
			int[] c = xf.cell(lx, lz);
			return new BlockPos(c[0], xf.y(ly), c[1]);
		}

		/** 古い実体（NPC・車・カート・電車・椅子など。プレイヤー以外）を消す範囲。電車のある舞台は線路の延長ぶん広くとる。 */
		AABB clearBox() {
			boolean train = false;
			for (MapData.Marker mk : data.markers) if (mk.type().equals("train_rail")) { train = true; break; }
			double m = train ? 120.0 : 16.0;
			return box().inflate(m, 8.0, m);
		}

		AABB box() { return new AABB(minX, minY - PAD_BELOW, minZ, maxX + 1, maxY + 1 + PAD_ABOVE, maxZ + 1); }
	}

	// ---------------------------------------------------------------------------------------------------
	static final class Job {
		final ServerLevel level;
		final UUID playerId;
		final String what;
		final List<Part> parts;
		final long totalCells;
		final Set<Long> forcedByUs = new HashSet<>();
		boolean started;
		int partIdx;
		long cursor;
		long doneCells;
		int waitTicks;
		int ticks;
		Queue<Runnable> spawns;
		int npcs, cars, carts;
		boolean npcApiMissing;

		Job(ServerLevel level, UUID playerId, String what, List<Part> parts) {
			this.level = level;
			this.playerId = playerId;
			this.what = what;
			this.parts = parts;
			long t = 0;
			for (Part p : parts) t += p.cells;
			this.totalCells = t;
		}

		private void forceChunks() {
			for (Part p : parts) {
				for (int cx = (p.minX >> 4); cx <= (p.maxX >> 4); cx++) {
					for (int cz = (p.minZ >> 4); cz <= (p.maxZ >> 4); cz++) {
						long key = ChunkPos.pack(cx, cz);
						if (!level.getForceLoadedChunks().contains(key)) {
							level.setChunkForced(cx, cz, true);
							forcedByUs.add(key);
						}
					}
				}
			}
		}

		private void clearEntities() {
			for (Part p : parts) {
				for (Entity e : level.getEntities((Entity) null, p.clearBox(), x -> !(x instanceof Player))) e.discard();
			}
		}

		private void unforceChunks() {
			for (long key : forcedByUs) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
			forcedByUs.clear();
		}

		/** 終わったら true。 */
		boolean tick(MinecraftServer server) {
			ticks++;
			if (!started) {
				started = true;
				forceChunks();
				clearEntities();
			}
			if (partIdx < parts.size()) {
				placeBlocks();
				if (ticks % 10 == 0) progress(server);
				return false;
			}
			if (spawns == null) {
				clearEntities();                       // 建てている間に出てきた古い実体（電車など）も、新しく出す前にもう一度消す
				spawns = new ArrayDeque<>();
				for (Part p : parts) queueSpawns(p);
			}
			for (int i = 0; i < SPAWNS_PER_TICK && !spawns.isEmpty(); i++) spawns.poll().run();
			if (!spawns.isEmpty()) {
				if (ticks % 10 == 0) progress(server);
				return false;
			}
			finish(server);
			return true;
		}

		private void placeBlocks() {
			Part p = parts.get(partIdx);
			BlockState dirt = Blocks.DIRT.defaultBlockState();
			BlockState air = Blocks.AIR.defaultBlockState();
			int w = p.data.w, d = p.data.d, h = p.data.h;
			long layerSize = (long) w * d;
			BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
			long lastChunk = Long.MIN_VALUE;
			for (int n = 0; n < BLOCKS_PER_TICK && cursor < p.cells; n++, cursor++, doneCells++) {
				int layer = (int) (cursor / layerSize);
				int rem = (int) (cursor % layerSize);
				int lz = rem / w, lx = rem % w;
				int ly = layer - PAD_BELOW;
				int[] c = p.xf.cell(lx, lz);
				long chunk = ChunkPos.pack(c[0] >> 4, c[1] >> 4);
				if (chunk != lastChunk) {
					// 読み込み待ち（長引いたらそのまま置く＝同期で読み込まれる）
					if (!level.hasChunk(c[0] >> 4, c[1] >> 4) && waitTicks < 100) {
						waitTicks++;
						return;
					}
					waitTicks = 0;
					lastChunk = chunk;
				}
				BlockState st;
				if (ly < 0) st = dirt;
				else if (ly >= h) st = air;
				else st = p.states[p.data.cells[(ly * d + lz) * w + lx] & 0xFFFF];
				mp.set(c[0], p.xf.y(ly), c[1]);
				if (level.getBlockState(mp) != st) level.setBlock(mp, st, Block.UPDATE_CLIENTS);
			}
			if (cursor >= p.cells) {
				// 古い NPC・車・アイテムなどを消してから、あとで新しく出す
				for (Entity e : level.getEntities((Entity) null, p.clearBox(), x -> !(x instanceof Player))) e.discard();
				partIdx++;
				cursor = 0;
			}
		}

		private void queueSpawns(Part p) {
			NpcApi api = NpcApi.get();
			if (api == null) npcApiMissing = true;
			int idx = 0;
			for (MapData.Marker mk : p.data.markers) {
				int[] v = mk.v();
				switch (mk.type()) {
					case "npc" -> {
						if (api == null) break;
						BlockPos pos = p.pos(v[0], v[1], v[2]);
						NpcRole role;
						try { role = NpcRole.valueOf(mk.str()); } catch (IllegalArgumentException e) { break; }
						int radius = v[3];
						spawns.add(() -> {
							if (api.spawnNpc(level, pos, role, radius) != null) npcs++;
						});
					}
					case "car_lane" -> {
						if (api == null) break;
						List<BlockPos> lane = new ArrayList<>();
						for (int i = 1; i + 2 < v.length; i += 3) lane.add(p.pos(v[i], v[i + 1], v[i + 2]));
						int color = v[0];
						spawns.add(() -> {
							if (api.spawnCar(level, lane, color) != null) cars++;
						});
					}
					case "cart" -> {
						double[] pt = p.xf.point(v[0] + 0.5, v[2] + 0.5);
						double y = p.xf.y(v[1]);
						float yaw = (idx * 53 % 360);
						spawns.add(() -> spawnCart(pt[0], y, pt[1], yaw));
						idx++;
					}
					default -> {}
				}
			}
		}

		private void spawnCart(double x, double y, double z, float yaw) {
			Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(Meiwaku.id("shopping_cart"));
			if (type.isEmpty()) return;        // props 側がまだ無ければ飛ばす
			Entity e = type.get().create(level, EntitySpawnReason.COMMAND);
			if (e == null) return;
			e.snapTo(x, y, z, yaw, 0f);
			if (level.addFreshEntity(e)) carts++;
		}

		private void progress(MinecraftServer server) {
			ServerPlayer pl = server.getPlayerList().getPlayer(playerId);
			if (pl == null) return;
			int pct;
			if (partIdx < parts.size()) pct = (int) (doneCells * 90 / Math.max(1, totalCells));
			else pct = 90 + (spawns == null ? 0 : 10 - (int) Math.min(10, spawns.size() / 2));
			pl.sendOverlayMessage(Component.translatable("meiwaku.maps.build.progress", pct, Component.translatable("meiwaku.maps.name." + what)));
		}

		private void finish(MinecraftServer server) {
			MapStore store = MapStore.get(server);
			String dim = MapApiImpl.dimKey(level);
			for (Part p : parts) {
				MapData.Marker ex = p.data.markers("exit").isEmpty() ? null : p.data.markers("exit").get(0);
				double[] pt;
				double ey;
				if (ex != null) {
					pt = p.xf.point(ex.v()[0] + 0.5, ex.v()[2] + 0.5);
					ey = p.xf.y(ex.v()[1]);
				} else {
					pt = p.xf.point(p.data.anchorX + 0.5, p.data.anchorZ + 0.5);
					ey = p.xf.y(p.data.anchorY);
				}
				double sx = MapStore.Entry.NO_SPAWN, sy = MapStore.Entry.NO_SPAWN, sz = MapStore.Entry.NO_SPAWN;
				if (!p.data.markers("spawn").isEmpty()) {
					MapData.Marker sp = p.data.markers("spawn").get(0);
					double[] spt = p.xf.point(sp.v()[0] + 0.5, sp.v()[2] + 0.5);
					sx = spt[0]; sy = p.xf.y(sp.v()[1]); sz = spt[1];
				}
				store.put(new MapStore.Entry(p.data.name.startsWith("road") ? "road" : p.data.name, dim, p.minX, p.minY, p.minZ, p.maxX, p.maxY, p.maxZ, pt[0], ey, pt[1], sx, sy, sz));
			}
			unforceChunks();
			ServerPlayer pl = server.getPlayerList().getPlayer(playerId);
			if (pl != null) {
				pl.sendOverlayMessage(Component.translatable("meiwaku.maps.build.done_bar", Component.translatable("meiwaku.maps.name." + what)));
				pl.sendSystemMessage(Component.translatable("meiwaku.maps.build.done", Component.translatable("meiwaku.maps.name." + what), npcs, cars, carts));
				if (npcApiMissing) pl.sendSystemMessage(Component.translatable("meiwaku.maps.build.npc_missing"));
			}
		}

		void abort(MinecraftServer server, RuntimeException e) {
			unforceChunks();
			ServerPlayer pl = server.getPlayerList().getPlayer(playerId);
			if (pl != null) pl.sendSystemMessage(Component.translatable("meiwaku.maps.build.failed", String.valueOf(e.getMessage())));
		}
	}

	private MapBuilder() {}
}
