package dev.meiwaku.extra;

import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 音・粒子・撮れ高イベントの小さな共通ヘルパー。 */
public final class Fx {
	/** その場所から全員に聞こえる音（距離で減衰）。 */
	public static void sound(Level level, Vec3 p, SoundEvent s, float vol, float pitch) {
		level.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	/** 1 人のプレイヤーだけに、その人の位置で鳴らす（館内放送用。距離で減衰しない）。 */
	public static void soundTo(ServerPlayer to, SoundEvent s, float vol, float pitch) {
		to.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.MASTER,
			to.getX(), to.getY(), to.getZ(), vol, pitch, to.level().getRandom().nextLong()));
	}

	public static void particles(ServerLevel level, ParticleOptions o, Vec3 p, int count, double dx, double dy, double dz, double speed) {
		level.sendParticles(o, p.x, p.y, p.z, count, dx, dy, dz, speed);
	}

	/** 撮れ高イベントを出す。 */
	public static void prank(ServerLevel level, PrankType type, Vec3 pos, UUID actor, Entity victim, float intensity, String detail) {
		PrankEvents.fire(new PrankEvent(level, type, pos, actor, victim, intensity, detail));
	}

	public static void prank(ServerLevel level, PrankType type, Vec3 pos, UUID actor) {
		prank(level, type, pos, actor, null, 1.0F, "");
	}

	/** その場に一番近いプレイヤーの UUID（いなければ null）。出来事の actor にする。 */
	public static UUID nearestActor(ServerLevel level, Vec3 pos, double range) {
		Player p = level.getNearestPlayer(pos.x, pos.y, pos.z, range, false);
		return p == null ? null : p.getUUID();
	}

	private Fx() {}
}
