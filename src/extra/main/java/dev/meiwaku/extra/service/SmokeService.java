package dev.meiwaku.extra.service;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 煙玉の煙。着弾点から 8 秒間、半径 6 にカラフルな粒子が広がる（無害）。中の NPC は逃げ、プレイヤーは視界がもやっとする。 */
public final class SmokeService {
	public static final double RADIUS = 6.0;
	public static final int DURATION = 20 * 8;
	private static final int[] COLORS = {0xFF3B3B, 0xFFB020, 0xFFE83B, 0x4CD964, 0x2EC4FF, 0x5B6BFF, 0xE45BFF, 0xFF7AC8};

	private static final class Cloud {
		final ServerLevel level; final Vec3 center; final long end; final UUID owner;
		final Set<UUID> fled = new HashSet<>();
		Cloud(ServerLevel level, Vec3 center, long end, UUID owner) { this.level = level; this.center = center; this.end = end; this.owner = owner; }
	}

	private static final List<Cloud> CLOUDS = new ArrayList<>();

	public static void burst(ServerLevel level, Vec3 center, UUID owner) {
		long now = level.getServer().getTickCount();
		CLOUDS.add(new Cloud(level, center, now + DURATION, owner));
		Fx.sound(level, center, ExtraSounds.PUFF, 1.5F, 1.0F);
		Fx.particles(level, ParticleTypes.POOF, center.add(0.0, 0.5, 0.0), 40, 1.5, 0.8, 1.5, 0.15);
		Fx.particles(level, ParticleTypes.CLOUD, center.add(0.0, 0.5, 0.0), 40, 2.0, 1.0, 2.0, 0.1);
		Fx.prank(level, PrankType.SMOKE_PANIC, center, owner, null, 1.0F, "煙玉");
	}

	static void tick(MinecraftServer server) {
		if (CLOUDS.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Cloud> it = CLOUDS.iterator(); it.hasNext();) {
			Cloud c = it.next();
			if (now >= c.end) { it.remove(); continue; }
			if (now % 2 == 0) puffs(c);
			if (now % 8 == 0) effects(c);
		}
	}

	private static void puffs(Cloud c) {
		RandomSource r = c.level.getRandom();
		long left = c.end - c.level.getServer().getTickCount();
		double scale = left < 30 ? Math.max(0.3, left / 30.0) : 1.0; // 終わり際はしぼむ
		for (int i = 0; i < 6; i++) {
			double a = r.nextDouble() * Math.PI * 2.0;
			double d = Math.sqrt(r.nextDouble()) * RADIUS * scale;
			Vec3 p = c.center.add(Math.cos(a) * d, r.nextDouble() * 3.0, Math.sin(a) * d);
			int col = COLORS[r.nextInt(COLORS.length)];
			c.level.sendParticles(new DustParticleOptions(col, 3.0F), p.x, p.y, p.z, 3, 0.8, 0.6, 0.8, 0.0);
		}
		Vec3 q = c.center.add((r.nextDouble() - 0.5) * 8.0, r.nextDouble() * 2.5, (r.nextDouble() - 0.5) * 8.0);
		c.level.sendParticles(ParticleTypes.CLOUD, q.x, q.y, q.z, 2, 0.5, 0.3, 0.5, 0.01);
	}

	private static void effects(Cloud c) {
		Player owner = c.owner != null ? c.level.getPlayerByUUID(c.owner) : null;
		for (ServerPlayer p : c.level.players()) {
			if (p.position().add(0.0, 1.0, 0.0).distanceToSqr(c.center) > RADIUS * RADIUS) continue;
			// 盲目を 20tick だけ重ね続ける（バニラは残り 20tick 未満でフォグが緩むので「もやっ」程度になる）
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0, true, false));
		}
		for (Entity e : Npcs.near(c.level, c.center, RADIUS, null)) {
			if (!c.fled.add(e.getUUID())) continue;
			((MeiwakuNpc) e).react(Reaction.FLEE, owner != null ? owner : e);
		}
	}

	static void clear() { CLOUDS.clear(); }

	private SmokeService() {}
}
