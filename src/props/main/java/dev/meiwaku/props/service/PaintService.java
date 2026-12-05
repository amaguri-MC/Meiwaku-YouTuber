package dev.meiwaku.props.service;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** ペンキ風船の着弾処理。ブロックを色付き羊毛／テラコッタに一時置換し、60秒で元に戻す。 */
public final class PaintService {
	private static final int RESTORE_TICKS = 20 * 60;
	private static final int MAX_BLOCKS = 40;

	private static final class Painted {
		final ServerLevel level;
		final BlockPos pos;
		final BlockState original;
		BlockState painted;
		long due;

		Painted(ServerLevel level, BlockPos pos, BlockState original, BlockState painted, long due) {
			this.level = level; this.pos = pos; this.original = original; this.painted = painted; this.due = due;
		}
	}

	private static final Map<String, Painted> PAINTED = new HashMap<>();

	private static String key(ServerLevel l, BlockPos p) {
		return l.dimension().identifier() + "@" + p.asLong();
	}

	public static void splat(ServerLevel level, Vec3 at, DyeColor dye, UUID actor, Entity victim) {
		RandomSource r = level.getRandom();
		int rgb = dye.getTextureDiffuseColor() & 0xFFFFFF;
		long now = level.getServer().getTickCount();
		int n = 0;
		BlockPos c = BlockPos.containing(at);
		List<BlockPos> cand = new ArrayList<>();
		for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
			BlockPos p = c.offset(dx, dy, dz);
			double d = Vec3.atCenterOf(p).distanceTo(at);
			if (d > 2.1) continue;
			if (r.nextDouble() < (d - 0.8) * 0.45) continue; // 縁ほど欠けて、ペンキの飛沫らしく
			cand.add(p);
		}
		for (BlockPos p : cand) {
			if (n >= MAX_BLOCKS) break;
			BlockState s = level.getBlockState(p);
			String k = key(level, p);
			Painted ex = PAINTED.get(k);
			BlockState base = ex != null ? ex.original : s;
			if (ex == null && !paintable(level, p, s)) continue;
			Block nb = r.nextInt(3) == 0 ? Blocks.DYED_TERRACOTTA.pick(dye) : Blocks.WOOL.pick(dye);
			BlockState ns = nb.defaultBlockState();
			level.setBlock(p, ns, Block.UPDATE_CLIENTS);
			if (ex != null) { ex.painted = ns; ex.due = now + RESTORE_TICKS; }
			else PAINTED.put(k, new Painted(level, p.immutable(), base, ns, now + RESTORE_TICKS));
			n++;
		}
		DustParticleOptions dust = new DustParticleOptions(rgb, 1.8F);
		level.sendParticles(dust, at.x, at.y, at.z, 40, 0.8, 0.8, 0.8, 0.05);
		if (victim != null) {
			level.sendParticles(dust, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 50, 0.4, 0.6, 0.4, 0.08);
		}
		Fx.sound(level, at, ModSounds.SPLAT, 1.0F, 0.85F + r.nextFloat() * 0.3F);
		Fx.prank(level, PrankType.PAINT_SPLAT, at, actor, victim, 1.0F + Math.min(1.0F, n / 30.0F), dye.getName());
	}

	/** 置換してよいブロックか: 実体のない不透明な完全ブロックで、壊せて、どこかの面が外気に触れている。 */
	private static boolean paintable(ServerLevel level, BlockPos p, BlockState s) {
		if (s.isAir() || s.hasBlockEntity() || !s.isSolidRender() || s.getDestroySpeed(level, p) < 0.0F) return false;
		for (Direction d : Direction.values()) {
			if (!level.getBlockState(p.relative(d)).isSolidRender()) return true;
		}
		return false;
	}

	static void tick(MinecraftServer server) {
		if (PAINTED.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Painted> it = PAINTED.values().iterator(); it.hasNext();) {
			Painted pt = it.next();
			if (pt.due > now) continue;
			restore(pt);
			it.remove();
		}
	}

	private static void restore(Painted pt) {
		if (pt.level.getBlockState(pt.pos) == pt.painted) pt.level.setBlock(pt.pos, pt.original, Block.UPDATE_CLIENTS);
	}

	/** サーバー停止時: 全部元に戻す（ペンキが永久に残らないように）。 */
	static void restoreAll() {
		for (Painted pt : PAINTED.values()) restore(pt);
		PAINTED.clear();
	}

	private PaintService() {}
}
