package dev.meiwaku.npc;

import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.npc.logic.ReactionRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 出来事（PrankEvents）を聞いて、近くの NPC を反応させる。
 * type.reaction==true（NPC 自身の反応・車・撮影者本人）は無視するので、反応が反応を呼ぶ連鎖は起きない。
 */
public final class NpcReactions {
	private static final Random RNG = new Random();
	/** 1つの出来事で反応する NPC の上限（近い順。victim は必ず含める）。 */
	private static final int MAX_REACTORS = 14;

	public static void onPrank(PrankEvent e) {
		PrankType type = e.type();
		if (type.reaction) return; // 無限連鎖防止
		ServerLevel level = e.level();
		if (level == null || e.pos() == null) return;
		double radius = ReactionRules.radius(type, e.intensity());
		Vec3 pos = e.pos();
		Player cause = e.actor() == null ? null : level.getPlayerByUUID(e.actor());
		boolean good = ReactionRules.isGood(type);
		if (good && cause != null) NpcGoodDeeds.grant(level, cause.getUUID()); // 警備員・店員は30秒追わない

		AABB box = new AABB(pos.x - radius, pos.y - 8, pos.z - radius, pos.x + radius, pos.y + 8, pos.z + radius);
		List<NpcEntity> near = level.getEntitiesOfClass(NpcEntity.class, box,
			n -> !n.isDeadOrDying() && n.distanceToSqr(pos) <= radius * radius);
		near.sort((a, b) -> Double.compare(a.distanceToSqr(pos), b.distanceToSqr(pos)));
		List<NpcEntity> targets = new ArrayList<>();
		Entity victim = e.victim();
		if (victim instanceof NpcEntity v && !v.isDeadOrDying()) targets.add(v); // victim は確定で反応
		for (NpcEntity n : near) {
			if (targets.size() >= MAX_REACTORS) break;
			if (!targets.contains(n)) targets.add(n);
		}
		for (NpcEntity n : targets) {
			boolean isVictim = n == victim;
			double dist = Math.sqrt(n.distanceToSqr(pos));
			ReactionRules.Decision d = ReactionRules.decide(type, n.role(), isVictim, dist, radius, RNG);
			if (d == null) continue;
			if (good) { // 好意的な反応（お礼を言う本人＝助けられた NPC は自分のお礼セリフがあるので除く）
				if (!isVictim) n.praise(cause);
				continue;
			}
			n.reactInternal(d.first(), cause, isVictim);
			if (d.then() != null) n.queue(d.then(), d.thenDelay(), cause);
		}
	}

	/** pos の半径 radius の NPC（exclude 以外）の近い順 max 体に reaction をさせる。 */
	public static void broadcast(ServerLevel level, Vec3 pos, double radius, Reaction reaction, Entity cause, NpcEntity exclude, int max) {
		AABB box = new AABB(pos.x - radius, pos.y - 6, pos.z - radius, pos.x + radius, pos.y + 6, pos.z + radius);
		List<NpcEntity> list = level.getEntitiesOfClass(NpcEntity.class, box,
			n -> n != exclude && !n.isDeadOrDying() && n.distanceToSqr(pos) <= radius * radius);
		list.sort((a, b) -> Double.compare(a.distanceToSqr(pos), b.distanceToSqr(pos)));
		int count = 0;
		for (NpcEntity n : list) {
			n.react(reaction, cause); // クールダウン中の NPC は反応しない
			if (++count >= max) break;
		}
	}

	private NpcReactions() {}
}
