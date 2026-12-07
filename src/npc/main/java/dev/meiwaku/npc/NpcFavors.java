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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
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
		String noun;
		String favorId;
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
			if (q.type == Type.DELIVER && n.getUUID().equals(q.destNpc)) { // 荷物の届け先の NPC
				ItemStack pk = findFavorItem(p, q.favorId);
				if (pk != null) {
					pk.shrink(1);
					complete(level, q, p, n);
				} else if (hasOtherFavorItem(p, held)) {
					bar(p, "これは私宛ての荷物じゃないです");
					n.sayText('N', "それは違う荷物ですね…", 50);
				} else {
					bar(p, "荷物を持っていない（「" + PACKAGE_NAME + "」を持ってから話しかけよう）");
					n.sayText('N', "荷物はまだですか？", 50);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
			if (n.getUUID().equals(q.giver)) { // お願いした本人
				if (q.type == Type.LOST_ITEM) {
					ItemStack it = findFavorItem(p, q.favorId); // 持ち物のどこにあっても渡せる
					if (it != null) {
						it.shrink(1);
						complete(level, q, p, n);
					} else if (hasOtherFavorItem(p, held)) {
						bar(p, "これは私の" + q.noun + "じゃないです");
						n.sayText('N', "それは私のじゃないです…", 50);
					} else {
						bar(p, q.noun + "を持っていない（光っている「" + q.itemName + "」を拾ってから話しかけよう）");
						n.sayText('N', NpcLines.REMIND[RND.nextInt(NpcLines.REMIND.length)], 50);
					}
				} else if (q.type == Type.DELIVER) {
					bar(p, "荷物を届け先に渡そう（光の柱の場所）");
					n.sayText('N', NpcLines.REMIND[RND.nextInt(NpcLines.REMIND.length)], 50);
				} else {
					bar(p, "目的地（光の柱）まで一緒に歩こう");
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

	/** お願いの品か（CUSTOM_DATA の favorId で照合。名前や ItemStack の同一性は拾うと変わるので使わない）。 */
	private static String favorIdOf(ItemStack st) {
		if (st == null || st.isEmpty()) return "";
		CustomData cd = st.get(DataComponents.CUSTOM_DATA);
		return cd == null ? "" : cd.copyTag().getStringOr("favorId", "");
	}

	private static void tagFavor(ItemStack st, String id) {
		CompoundTag t = new CompoundTag();
		t.putString("favorId", id);
		st.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
	}

	/** 持ち物のどこにあっても（手に持っていなくても）探す。 */
	private static ItemStack findFavorItem(Player p, String id) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (!st.isEmpty() && id.equals(favorIdOf(st))) return st;
		}
		return null;
	}

	/** 別のお願いの品（favorId が違う）を手に持っているか。 */
	private static boolean hasOtherFavorItem(Player p, ItemStack held) {
		return !favorIdOf(held).isEmpty();
	}

	private static void bar(Player p, String text) {
		if (p instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal(text), true);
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
		q.favorId = UUID.randomUUID().toString();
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
				tagFavor(st, q.favorId);
				q.noun = names[k].substring(5);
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
				tagFavor(pk, q.favorId);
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
		ACTIVE.put(p.getUUID(), q); // LOST_ITEM は目的地を持たない（以前はここで dest==null なら登録せず中断していた＝落とし物が一切クリアできない原因）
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
			if (level.getGameTime() >= q.expire) { cancel(level, q, p, true); continue; }
			Entity ge = level.getEntity(q.giver);
			if (ge instanceof NpcEntity gd && gd.isDeadOrDying()) { cancel(level, q, p, true); continue; }
			if (!(ge instanceof NpcEntity giver)) continue; // チャンクが読み込まれていない間は待つ（期限が来れば取り消し）
			NpcEntity destNpc = null;
			if (q.destNpc != null) {
				Entity de = level.getEntity(q.destNpc);
				if (de instanceof NpcEntity d && !d.isDeadOrDying()) { destNpc = d; q.dest = d.position(); }
				else if (de instanceof NpcEntity) { cancel(level, q, p, true); continue; } // 届け先が倒れた
				else continue; // 届け先のチャンクが未読込の間は待つ
			}
			long t = level.getGameTime();
			if (q.dest != null && t % 10 == 0) { // 目的地を光の柱で示す
				for (int i = 0; i < 14; i++) level.sendParticles(ParticleTypes.END_ROD, q.dest.x, q.dest.y + i, q.dest.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			switch (q.type) {
				case DELIVER -> {
					if (q.destNpc == null && q.dest != null && p.distanceToSqr(q.dest) < 9.0 && takePackage(p, q.favorId)) complete(level, q, p, giver);
				}
				case GUIDE -> {
					if (giver.distanceTo(p) > 30.0) { cancel(level, q, p, true); continue; }
					if (!giver.brain().isGuiding() && t % 10 == 0 && !giver.isFallen()) giver.brain().startGuide(p, q.dest);
					if (giver.distanceToSqr(q.dest) < 20.0 && giver.distanceTo(p) < 10.0) complete(level, q, p, giver);
				}
				case LOST_ITEM -> { // 落とし物が消えた（時間・他人が拾った等）かつ持っていなければ、近くに置き直す
					if (t % 100 == 0 && q.itemEntity != null && !(level.getEntity(q.itemEntity) instanceof ItemEntity)
						&& findFavorItem(p, q.favorId) == null) respawnLostItem(level, q, giver);
				}
			}
		}
	}

	private static void respawnLostItem(ServerLevel level, Quest q, NpcEntity giver) {
		BlockPos spot = null;
		for (int i = 0; i < 12 && spot == null; i++) spot = NpcWorld.randomStandable(level, giver.blockPosition(), 16, RND, 4);
		if (spot == null) return;
		ItemStack st = new ItemStack(q.itemName.endsWith("財布") ? Items.LEATHER : q.itemName.endsWith("鍵") ? Items.TRIPWIRE_HOOK : Items.CLOCK);
		st.set(DataComponents.CUSTOM_NAME, Component.literal(q.itemName));
		tagFavor(st, q.favorId);
		ItemEntity ie = new ItemEntity(level, spot.getX() + 0.5, spot.getY() + 0.3, spot.getZ() + 0.5, st);
		ie.setUnlimitedLifetime();
		ie.setGlowingTag(true);
		level.addFreshEntity(ie);
		q.itemEntity = ie.getUUID();
	}

	private static boolean takePackage(Player p, String id) {
		ItemStack st = findFavorItem(p, id);
		if (st == null) return false;
		st.shrink(1);
		return true;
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
