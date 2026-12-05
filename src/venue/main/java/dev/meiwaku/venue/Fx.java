package dev.meiwaku.venue;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 音・粒子・撮れ高・NPC 探しの小さな共通ヘルパー。 */
public final class Fx {
	public static void sound(Level level, Vec3 p, SoundEvent s, float vol, float pitch) {
		level.playSound(null, p.x, p.y, p.z, s, SoundSource.BLOCKS, vol, pitch);
	}

	public static void particles(ServerLevel level, ParticleOptions o, Vec3 p, int count, double dx, double dy, double dz, double speed) {
		level.sendParticles(o, p.x, p.y, p.z, count, dx, dy, dz, speed);
	}

	public static void prank(ServerLevel level, PrankType type, Vec3 pos, UUID actor, Entity victim, float intensity, String detail) {
		PrankEvents.fire(new PrankEvent(level, type, pos, actor, victim, intensity, detail));
	}

	public static UUID nearestActor(ServerLevel level, Vec3 pos, double range) {
		Player p = level.getNearestPlayer(pos.x, pos.y, pos.z, range, false);
		return p == null ? null : p.getUUID();
	}

	/** 指定の役の NPC（近い順）。 */
	public static List<Entity> npcs(ServerLevel level, Vec3 pos, NpcRole role, double range) {
		AABB box = new AABB(pos, pos).inflate(range);
		List<Entity> out = new ArrayList<>(level.getEntities((Entity) null, box, e -> e instanceof MeiwakuNpc n && n.role() == role && e.isAlive()));
		out.sort((a, b) -> Double.compare(a.distanceToSqr(pos), b.distanceToSqr(pos)));
		return out;
	}

	public static Entity nearestNpc(ServerLevel level, Vec3 pos, NpcRole role, double range) {
		List<Entity> l = npcs(level, pos, role, range);
		return l.isEmpty() ? null : l.get(0);
	}

	/** 近くの指定の役の NPC を1体反応させる。反応させたら NPC を返す。 */
	public static Entity react(ServerLevel level, Vec3 pos, NpcRole role, double range, Reaction r, Entity cause) {
		Entity n = nearestNpc(level, pos, role, range);
		if (n instanceof MeiwakuNpc m) { m.react(r, cause); return n; }
		return null;
	}

	/** アクションバーに日本語メッセージ（サーバー側のプレイヤーだけ）。 */
	public static void overlay(Player p, String text) {
		if (p instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal(text));
	}

	private Fx() {}
}
