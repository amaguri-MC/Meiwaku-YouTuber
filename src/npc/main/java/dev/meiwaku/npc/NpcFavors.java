package dev.meiwaku.npc;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.npc.logic.NpcLines;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * 人助け（お願い）。NPC に右クリックで話しかけると、ときどき「？」の NPC がお願いを始める。
 * ① 落とし物探し ② 荷物運び ③ 道案内 ④ 転んだ人を起こす（SLIP_FALL で倒れた NPC を右クリック）。
 * 達成で お礼セリフ + HELP_NPC（actor=プレイヤー, victim=NPC）。失敗・放置は時間で取り消し。
 * サーバースレッド専用。保存しない（再起動で取り消し）。
 */
final class NpcFavors {
	enum Type { LOST_ITEM, DELIVER, GUIDE }

	private static final class Quest {
		UUID player, giver;
		Type type;
		long expire;
		String itemName;
		UUID itemEntity;
		Vec3 dest;
		UUID destNpc;
	}

	private static final Map<UUID, Quest> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> HELP_UP_CD = new HashMap<>();
	private static final Random RND = new Random();

	static final int OFFER_TTL = 20 * 120;
	static final int QUEST_TTL = 20 * 180;
	private static final int HELP_UP_COOLDOWN = 20 * 60;
	private static final String PACKAGE_NAME = "お届け物";

	private static boolean hasQuestFrom(UUID giver) {
		for (Quest q : ACTIVE.values()) if (q.giver.equals(giver) || giver.equals(q.destNpc)) return true;
		return false;
	}

	// ------------------------------------------------------------------ お願いを持つ NPC を決める

	/** 100tick ごとに NPC から呼ぶ。プレイヤーが近くにいて、そのマップで「？」が2〜3人に満たなければ確率で頭上に「？」。 */
	static void maybeOffer(NpcEntity n) {
		if (!(n.level() instanceof ServerLevel level)) return;
		if (n.role() == dev.meiwaku.core.npc.NpcRole.SECURITY || n.isFallen() || n.isPassenger()) return;
		if (n.brain().isBusy() || hasQuestFrom(n.getUUID())) return;
		if (level.getNearestPlayer(n, 24.0) == null) return;
		String area = NpcBans.areaKey(level, n.blockPosition());
		int cap = 2 + Math.floorMod(area.hashCode(), 2); // マップごとに同時に2〜3人
		int count = 0;
		for (NpcEntity o : level.getEntitiesOfClass(NpcEntity.class, n.getBoundingBox().inflate(48.0, 12.0, 48.0))) {
			if (o.hasRequest() && NpcBans.areaKey(level, o.blockPosition()).equals(area)) count++;
		}
		if (count >= cap || RND.nextFloat() > 0.2F) return;
		n.setRequest(RND.nextInt(Type.values().length), OFFER_TTL);
	}

	// ------------------------------------------------------------------ 右クリック

	/** 右クリックの処理。このクラスが扱わないなら null（通常の動作）。 */
	static InteractionResult interact(ServerLevel level, NpcEntity n, Player p, ItemStack held) {
		Quest q = ACTIVE.get(p.getUUID());
		// ④ 転んでいる人を起こす
		if (n.isFallen()) return helpUp(level, n, p);
		if (q != null) {
			if (q.type == Type.DELIVER && n.getUUID().equals(q.destNpc)) {
				if (isNamed(held, PACKAGE_NAME)) {
					held.shrink(1);
					complete(level, q, p, n);
				} else {
					n.sayText('N', "荷物はまだですか？", 50);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
			if (n.getUUID().equals(q.giver)) {
				if (q.type == Type.LOST_ITEM && isNamed(held, q.itemName)) {
					held.shrink(1);
					complete(level, q, p, n);
				} else {
					n.sayText('N', NpcLines.REMIND[RND.nextInt(NpcLines.REMIND.length)], 50);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
			return null;
		}
		if (n.hasRequest()) {
			start(level, n, p);
			return InteractionResult.SUCCESS_SERVER;
		}
		return null;
	}

	private static boolean isNamed(ItemStack st, String name) {
		if (st == null || st.isEmpty()) return false;
		Component c = st.get(DataComponents.CUSTOM_NAME);
		return c != null && c.getString().equals(name);
	}

	private static InteractionResult helpUp(ServerLevel level, NpcEntity n, Player p) {
		n.brain().recoverFromFall();
		long now = level.getGameTime();
		Long cd = HELP_UP_CD.get(n.getUUID());
		n.sayText('K', NpcLines.thanks(n.role(), RND), 80);
		n.voice(NpcSounds.LAUGH, net.minecraft.sounds.SoundEvents.VILLAGER_YES, 0.9F);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, n.getX(), n.getY() + 1.9, n.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
		if (cd == null || now >= cd) { // 同じ人で人助けを稼げないよう、1分に1回だけ HELP_NPC
			HELP_UP_CD.put(n.getUUID(), now + HELP_UP_COOLDOWN);
			n.fireType(PrankType.HELP_NPC, p, n);
			msg(p, "転んだ人を助け起こした！");
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	// ------------------------------------------------------------------ 開始

	private static void start(ServerLevel level, NpcEntity n, Player p) {
		Type type = Type.values()[Math.floorMod(n.requestType, Type.values().length)];
		n.clearRequest();
		Quest q = new Quest();
		q.player = p.getUUID();
		q.giver = n.getUUID();
		q.type = type;
		q.expire = level.getGameTime() + QUEST_TTL;
		switch (type) {
			case LOST_ITEM -> {
				BlockPos spot = null;
				for (int i = 0; i < 12 && spot == null; i++) spot = NpcWorld.randomStandable(level, n.blockPosition(), 16, RND, 4);
				if (spot == null) { n.sayText('N', NpcLines.REQUEST_FAIL[0], 50); return; }
				String[] names = {"落とし物の財布", "落とし物の鍵", "落とし物のスマホ"};
				int k = RND.nextInt(3);
				ItemStack st = new ItemStack(k == 0 ? Items.LEATHER : k == 1 ? Items.TRIPWIRE_HOOK : Items.CLOCK);
				st.set(DataComponents.CUSTOM_NAME, Component.literal(names[k]));
				ItemEntity ie = new ItemEntity(level, spot.getX() + 0.5, spot.getY() + 0.3, spot.getZ() + 0.5, st);
				ie.setUnlimitedLifetime();
				ie.setGlowingTag(true);
				level.addFreshEntity(ie);
				q.itemName = names[k];
				q.itemEntity = ie.getUUID();
				n.sayText('S', NpcLines.ASK_LOST[RND.nextInt(NpcLines.ASK_LOST.length)], 100);
				msg(p, "【お願い】" + names[k].substring(5) + "を落としたみたい。近く（16ブロック以内）で光っている「" + names[k]
					+ "」を拾って、本人に右クリックで渡そう！");
			}
			case DELIVER -> {
				NpcEntity dest = pickOtherNpc(level, n);
				Vec3 spot = dest == null ? farSpot(level, n, 12, 30) : null;
				if (dest == null && spot == null) { n.sayText('N', NpcLines.REQUEST_FAIL[0], 50); return; }
				ItemStack pk = new ItemStack(Items.PAPER);
				pk.set(DataComponents.CUSTOM_NAME, Component.literal(PACKAGE_NAME));
				if (!p.getInventory().add(pk)) p.drop(pk, false);
				n.sayText('S', NpcLines.ASK_DELIVER[RND.nextInt(NpcLines.ASK_DELIVER.length)], 100);
				if (dest != null) {
					q.destNpc = dest.getUUID();
					q.dest = dest.position();
					msg(p, "【お願い】「" + PACKAGE_NAME + "」を、光の柱が立っている" + dest.role().label + "に右クリックで渡そう！");
				} else {
					q.dest = spot;
					msg(p, "【お願い】「" + PACKAGE_NAME + "」を、光の柱が立っている場所まで運ぼう！ 近づくと届けられるよ。");
				}
			}
			case GUIDE -> {
				q.dest = farSpot(level, n, 18, 32);
				if (q.dest == null) { n.sayText('N', NpcLines.REQUEST_FAIL[0], 50); return; }
				n.sayText('S', NpcLines.ASK_GUIDE[RND.nextInt(NpcLines.ASK_GUIDE.length)], 100);
				msg(p, "【お願い】" + n.role().label + "を道案内しよう！ 光の柱の場所まで、はぐれないように一緒に歩いてね。");
				n.brain().startGuide(p, q.dest);
			}
		}
		if (q.dest == null) { n.sayText('N', NpcLines.REQUEST_FAIL[0], 50); return; }
		ACTIVE.put(p.getUUID(), q);
	}

	private static NpcEntity pickOtherNpc(ServerLevel level, NpcEntity n) {
		List<NpcEntity> list = new ArrayList<>();
		for (NpcEntity o : level.getEntitiesOfClass(NpcEntity.class, n.getBoundingBox().inflate(40.0, 8.0, 40.0))) {
			double d = o.distanceTo(n);
			if (o != n && !o.isDeadOrDying() && d >= 10.0) list.add(o);
		}
		return list.isEmpty() ? null : list.get(RND.nextInt(list.size()));
	}

	private static Vec3 farSpot(ServerLevel level, NpcEntity n, int min, int max) {
		for (int i = 0; i < 30; i++) {
			double ang = RND.nextDouble() * Math.PI * 2;
			double dist = min + RND.nextDouble() * (max - min);
			BlockPos probe = n.blockPosition().offset((int) Math.round(Math.cos(ang) * dist), 0, (int) Math.round(Math.sin(ang) * dist));
			if (!level.isLoaded(probe)) continue;
			BlockPos p = NpcWorld.findStandable(level, probe, 3, 4);
			if (p != null && !NpcWorld.onLane(level, p)) return Vec3.atBottomCenterOf(p);
		}
		return null;
	}

	// ------------------------------------------------------------------ 毎tick

	static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Quest q : new ArrayList<>(ACTIVE.values())) {
			ServerPlayer p = server.getPlayerList().getPlayer(q.player);
			if (p == null || !p.isAlive() || !(p.level() instanceof ServerLevel level)) { cancel(null, q, null, false); continue; }
			Entity ge = level.getEntity(q.giver);
			if (!(ge instanceof NpcEntity giver) || giver.isDeadOrDying()) { cancel(level, q, p, true); continue; }
			if (level.getGameTime() >= q.expire) { cancel(level, q, p, true); continue; }
			NpcEntity destNpc = null;
			if (q.destNpc != null) {
				if (level.getEntity(q.destNpc) instanceof NpcEntity d && !d.isDeadOrDying()) { destNpc = d; q.dest = d.position(); }
				else { cancel(level, q, p, true); continue; }
			}
			long t = level.getGameTime();
			if (q.dest != null && t % 10 == 0) { // 目的地を光の柱で示す
				for (int i = 0; i < 14; i++) level.sendParticles(ParticleTypes.END_ROD, q.dest.x, q.dest.y + i, q.dest.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			switch (q.type) {
				case DELIVER -> {
					if (q.destNpc == null && q.dest != null && p.distanceToSqr(q.dest) < 9.0 && takePackage(p)) complete(level, q, p, giver);
				}
				case GUIDE -> {
					if (giver.distanceTo(p) > 30.0) { cancel(level, q, p, true); continue; }
					if (!giver.brain().isGuiding() && t % 10 == 0 && !giver.isFallen()) giver.brain().startGuide(p, q.dest);
					if (giver.distanceToSqr(q.dest) < 20.0 && giver.distanceTo(p) < 10.0) complete(level, q, p, giver);
				}
				default -> { }
			}
		}
	}

	private static boolean takePackage(Player p) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (isNamed(st, PACKAGE_NAME)) { st.shrink(1); return true; }
		}
		return false;
	}

	// ------------------------------------------------------------------ 終了

	private static void complete(ServerLevel level, Quest q, Player p, NpcEntity thanker) {
		ACTIVE.remove(q.player);
		removeItem(level, q);
		NpcEntity giver = level.getEntity(q.giver) instanceof NpcEntity g ? g : thanker;
		for (NpcEntity n : new NpcEntity[] {giver, thanker}) {
			n.sayText('K', NpcLines.thanks(n.role(), RND), 90);
			n.voice(NpcSounds.LAUGH, net.minecraft.sounds.SoundEvents.VILLAGER_YES, 0.9F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, n.getX(), n.getY() + 1.9, n.getZ(), 6, 0.3, 0.2, 0.3, 0.0);
			n.brain().stopForReaction(p, 60);
			if (giver == thanker) break;
		}
		msg(p, "お願いを達成！ 「" + NpcLines.thanks(thanker.role(), RND) + "」");
		thanker.fireType(PrankType.HELP_NPC, p, thanker);
	}

	private static void cancel(ServerLevel level, Quest q, Player p, boolean notify) {
		ACTIVE.remove(q.player);
		if (level != null) {
			removeItem(level, q);
			if (level.getEntity(q.giver) instanceof NpcEntity g && !g.isDeadOrDying()) {
				g.sayText('N', NpcLines.REQUEST_FAIL[RND.nextInt(NpcLines.REQUEST_FAIL.length)], 70);
				if (g.brain().isGuiding()) g.brain().stopForReaction(null, 40);
			}
		}
		if (notify && p != null) msg(p, "お願いは取り消されました…");
	}

	private static void removeItem(ServerLevel level, Quest q) {
		if (q.itemEntity != null && level.getEntity(q.itemEntity) instanceof ItemEntity ie) ie.discard();
	}

	private static void msg(Player p, String text) {
		if (p instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal(text));
	}

	private NpcFavors() {}
}
