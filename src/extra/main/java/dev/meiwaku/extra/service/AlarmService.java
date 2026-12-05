package dev.meiwaku.extra.service;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraBlocks;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import dev.meiwaku.extra.block.AlarmClockBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 爆音目覚まし。セットされた時間で鳴り（範囲 20・5 秒）、殴ると止まる。近くで座っている NPC は飛び起きる。 */
public final class AlarmService {
	public static final int RING_TICKS = 20 * 5;
	public static final double RANGE = 20.0;

	private static final class Alarm {
		final ServerLevel level; final BlockPos pos; UUID setter;
		long due;          // 鳴り出す tick（armed のとき）
		long ringEnd = -1; // 鳴っている間の終了 tick（-1 = 鳴っていない）
		Alarm(ServerLevel level, BlockPos pos) { this.level = level; this.pos = pos; }
	}

	private static final List<Alarm> ALARMS = new ArrayList<>();

	private static Alarm find(ServerLevel level, BlockPos pos) {
		for (Alarm a : ALARMS) if (a.level == level && a.pos.equals(pos)) return a;
		return null;
	}

	/** 秒数をセット（以前のセットは上書き）。 */
	public static void arm(ServerLevel level, BlockPos pos, int seconds, UUID setter) {
		Alarm a = find(level, pos);
		if (a == null) { a = new Alarm(level, pos.immutable()); ALARMS.add(a); }
		a.setter = setter;
		a.ringEnd = -1;
		a.due = level.getServer().getTickCount() + seconds * 20L;
	}

	/** 止める（殴った・時間切れ・壊された）。 */
	public static void stop(ServerLevel level, BlockPos pos) {
		Alarm a = find(level, pos);
		if (a != null) ALARMS.remove(a);
		BlockState s = level.getBlockState(pos);
		if (s.is(ExtraBlocks.ALARM_CLOCK)) {
			level.setBlock(pos, s.setValue(AlarmClockBlock.PRESET, 0).setValue(AlarmClockBlock.RINGING, false), 3);
		}
	}

	static void tick(MinecraftServer server) {
		if (ALARMS.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Alarm> it = ALARMS.iterator(); it.hasNext();) {
			Alarm a = it.next();
			BlockState s = a.level.getBlockState(a.pos);
			if (!s.is(ExtraBlocks.ALARM_CLOCK)) { it.remove(); continue; }
			if (a.ringEnd < 0) {
				if (now >= a.due) startRing(a, s, now);
			} else {
				if (now >= a.ringEnd) {
					it.remove();
					a.level.setBlock(a.pos, s.setValue(AlarmClockBlock.PRESET, 0).setValue(AlarmClockBlock.RINGING, false), 3);
				} else if ((a.ringEnd - now) % 20 == 0) {
					ring(a);
				}
			}
		}
	}

	private static void startRing(Alarm a, BlockState s, long now) {
		a.ringEnd = now + RING_TICKS;
		a.level.setBlock(a.pos, s.setValue(AlarmClockBlock.RINGING, true), 3);
		Vec3 at = Vec3.atCenterOf(a.pos);
		ring(a);
		Player actor = a.setter != null ? a.level.getPlayerByUUID(a.setter) : null;
		if (actor == null) actor = a.level.getNearestPlayer(at.x, at.y, at.z, 32.0, false);
		UUID actorId = actor != null ? actor.getUUID() : a.setter;
		for (Entity e : Npcs.near(a.level, at, RANGE, MeiwakuNpc::isSitting)) {
			((MeiwakuNpc) e).react(Reaction.STARTLED, actor != null ? actor : e);
		}
		Fx.prank(a.level, PrankType.ALARM_CLOCK, at, actorId, null, 1.0F, "目覚まし");
	}

	/** 1 秒ごとの「ジリリリ」。音量 1.25 ＝ 約 20 ブロック先まで聞こえる。 */
	private static void ring(Alarm a) {
		Vec3 at = Vec3.atCenterOf(a.pos);
		Fx.sound(a.level, at, ExtraSounds.ALARM, 1.25F, 1.0F);
		Fx.particles(a.level, ParticleTypes.NOTE, at.add(0.0, 0.5, 0.0), 3, 0.3, 0.2, 0.3, 1.0);
	}

	static void clear() { ALARMS.clear(); }

	private AlarmService() {}
}
