package dev.meiwaku.venue.service;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import dev.meiwaku.venue.logic.NoiseMeter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 「騒がしさ」の集計所。図書館の noise_meter（半径16）と映画館の movie_screen（半径24）が「ゾーン」として登録され、
 * 音（サウンド）・走る・ジャンプ・チャットで上がり、時間で下がる。赤になると司書／映画館スタッフが動く。
 */
public final class NoiseHub {
	public enum Kind { LIBRARY, CINEMA }

	public static final class Zone {
		public final Kind kind;
		public final ServerLevel level;
		public final BlockPos pos;
		public final int radius;
		public final NoiseMeter meter = new NoiseMeter();
		long seen;
		UUID lastActor;

		Zone(Kind kind, ServerLevel level, BlockPos pos, int radius) {
			this.kind = kind; this.level = level; this.pos = pos; this.radius = radius;
		}

		boolean contains(Vec3 p) {
			double dx = p.x - (pos.getX() + 0.5), dz = p.z - (pos.getZ() + 0.5), dy = p.y - pos.getY();
			return dx * dx + dz * dz <= (double) radius * radius && Math.abs(dy) <= 12.0;
		}
	}

	public static final int LIBRARY_RADIUS = 16;
	public static final int CINEMA_RADIUS = 24;

	private static final List<Zone> ZONES = new ArrayList<>();
	private static final Cooldown<UUID> NPC_CD = new Cooldown<>(80);
	private static final Cooldown<UUID> PRANK_CD = new Cooldown<>(200);

	/** ブロックの tick から呼ぶ。登録または更新。cinema は半径内の既存ゾーンにまとめる。 */
	public static Zone touch(ServerLevel level, BlockPos pos, Kind kind) {
		long now = level.getServer().getTickCount();
		int radius = kind == Kind.LIBRARY ? LIBRARY_RADIUS : CINEMA_RADIUS;
		for (Zone z : ZONES) {
			if (z.level != level || z.kind != kind) continue;
			boolean same = kind == Kind.LIBRARY ? z.pos.equals(pos) : z.pos.distSqr(pos) <= (double) radius * radius;
			if (same) { z.seen = now; return z; }
		}
		Zone z = new Zone(kind, level, pos.immutable(), radius);
		z.seen = now;
		ZONES.add(z);
		return z;
	}

	/** その地点で出た騒音。amount は meter の単位（0〜100）。 */
	public static void noise(ServerLevel level, Vec3 p, double amount, UUID actor) {
		if (ZONES.isEmpty()) return;
		for (Zone z : ZONES) {
			if (z.level != level || !z.contains(p)) continue;
			z.meter.add(amount);
			if (actor != null) z.lastActor = actor;
		}
	}

	public static void onSound(ServerLevel level, double x, double y, double z, String path, float volume) {
		if (ZONES.isEmpty() || path.startsWith("venue.")) return;
		double amount = Math.min(3.0F, volume) * 6.0;
		if (amount < 0.5) return;
		noise(level, new Vec3(x, y, z), amount, Fx.nearestActor(level, new Vec3(x, y, z), 6.0));
	}

	public static void onJump(ServerPlayer p) {
		if (ZONES.isEmpty()) return;
		noise(p.level(), p.position(), 8.0, p.getUUID());
	}

	public static void onChat(ServerPlayer p) {
		if (ZONES.isEmpty()) return;
		noise(p.level(), p.position(), 16.0, p.getUUID());
	}

	public static NoiseMeter meterAt(ServerLevel level, BlockPos pos) {
		for (Zone z : ZONES) if (z.level == level && z.kind == Kind.LIBRARY && z.pos.equals(pos)) return z.meter;
		return null;
	}

	public static void tick(MinecraftServer server) {
		if (ZONES.isEmpty()) return;
		long now = server.getTickCount();
		if (now % 5 != 0) return;
		for (Iterator<Zone> it = ZONES.iterator(); it.hasNext();) {
			Zone z = it.next();
			if (now - z.seen > 100) { it.remove(); continue; }
			for (ServerPlayer p : z.level.players()) {
				if (p.isSpectator() || !z.contains(p.position())) continue;
				if (p.isSprinting()) { z.meter.add(3.5); z.lastActor = p.getUUID(); }
			}
			Set<NoiseMeter.Event> ev = z.meter.tick(5);
			if (!ev.isEmpty()) handle(z, ev);
		}
	}

	private static ServerPlayer culprit(Zone z) {
		ServerPlayer best = null;
		if (z.lastActor != null) {
			ServerPlayer p = z.level.getServer().getPlayerList().getPlayer(z.lastActor);
			if (p != null && z.contains(p.position())) best = p;
		}
		if (best == null) {
			double d = Double.MAX_VALUE;
			for (ServerPlayer p : z.level.players()) {
				double dd = p.distanceToSqr(z.pos.getX() + 0.5, z.pos.getY(), z.pos.getZ() + 0.5);
				if (z.contains(p.position()) && dd < d) { d = dd; best = p; }
			}
		}
		return best;
	}

	private static void say(Zone z, Component msg) {
		for (ServerPlayer p : z.level.players()) if (z.contains(p.position())) p.sendOverlayMessage(msg);
	}

	private static void handle(Zone z, Set<NoiseMeter.Event> ev) {
		ServerPlayer who = culprit(z);
		Vec3 c = Vec3.atCenterOf(z.pos);
		boolean lib = z.kind == Kind.LIBRARY;
		NpcRole role = lib ? NpcRole.LIBRARIAN : NpcRole.THEATER_STAFF;
		double range = lib ? 40.0 : 48.0;
		if (ev.contains(NoiseMeter.Event.SCOLD) && who != null) {
			Entity npc = Fx.nearestNpc(z.level, c, role, range);
			if (npc != null && NPC_CD.tryUse(npc.getUUID(), z.level.getServer().getTickCount())) {
				Fx.react(z.level, c, role, range, Reaction.SCOLD, who);
			}
			if (lib) {
				Vec3 at = npc != null ? npc.position() : c;
				Fx.sound(z.level, at, VenueSounds.SHH, 2.0F, 1.0F);
				say(z, Component.literal("司書「シーーーッ！」"));
			} else {
				if (npc != null) Fx.particles(z.level, net.minecraft.core.particles.ParticleTypes.END_ROD, npc.position().add(0, 1.6, 0), 12, 0.2, 0.2, 0.2, 0.05);
				who.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
				say(z, Component.literal("スタッフ「上映中はお静かに！」"));
				if (PRANK_CD.tryUse(who.getUUID(), z.level.getServer().getTickCount())) {
					Fx.prank(z.level, PrankType.MOVIE_DISTURB, who.position(), who.getUUID(), npc, 1.0F, "上映中");
				}
			}
		}
		if (ev.contains(NoiseMeter.Event.CHASE) && who != null) {
			Fx.react(z.level, c, role, range, Reaction.CHASE, who);
			say(z, Component.literal(lib ? "司書「出ていきなさい！」" : "スタッフ「退場してください！」"));
		}
		if (ev.contains(NoiseMeter.Event.MAXED) && who != null) {
			if (lib) Fx.prank(z.level, PrankType.LIBRARY_NOISE, who.position(), who.getUUID(), null, 1.5F, "図書館");
			else Fx.prank(z.level, PrankType.MOVIE_DISTURB, who.position(), who.getUUID(), null, 2.0F, "上映中");
		}
	}

	public static void clear() { ZONES.clear(); NPC_CD.clear(); PRANK_CD.clear(); }

	private NoiseHub() {}
}
