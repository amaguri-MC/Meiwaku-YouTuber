import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.npc.logic.NpcLines;
import dev.meiwaku.npc.logic.NpcSkins;
import dev.meiwaku.npc.logic.ReactionRules;
import java.util.List;
import java.util.Random;

/** MC 非依存部の自己テスト。実行は tools/npc/run_tests.sh */
public class LogicTest {
	static int fail;

	static void check(boolean ok, String msg) {
		if (!ok) { fail++; System.out.println("FAIL: " + msg); }
	}

	public static void main(String[] args) {
		Random rnd = new Random(1);
		// 1. セリフは役 x 反応で5個以上、重複なし、短い
		for (NpcRole role : NpcRole.values()) {
			for (Reaction r : Reaction.values()) {
				List<String> pool = NpcLines.pool(role, r);
				check(pool.size() >= 5, role + "/" + r + " lines=" + pool.size());
				check(pool.stream().distinct().count() == pool.size(), role + "/" + r + " duplicate");
				for (String l : pool) check(l.length() <= 24, "too long: " + l);
				check(!NpcLines.pick(role, r, rnd).isEmpty(), "pick");
				check(NpcLines.pickSeveral(role, r, 3, rnd).size() == 3, "pickSeveral");
			}
		}
		// 2. reaction==true の出来事には反応しない（無限連鎖しない）
		int rx = 0;
		for (PrankType t : PrankType.values()) {
			for (NpcRole role : NpcRole.values()) {
				for (int i = 0; i < 200; i++) {
					for (boolean victim : new boolean[] {false, true}) {
						ReactionRules.Decision d = ReactionRules.decide(t, role, victim, 5, 16, rnd);
						if (t.reaction) check(d == null, "reaction type must be ignored: " + t);
						else rx++;
					}
				}
			}
		}
		check(rx > 0, "some reactions exist");
		// 3. victim は必ず反応する（reaction==false のあらゆる種類 x 役）
		for (PrankType t : PrankType.values()) {
			if (t.reaction) continue;
			for (NpcRole role : NpcRole.values()) {
				for (int i = 0; i < 200; i++) {
					check(ReactionRules.decide(t, role, true, 0, 16, rnd) != null, "victim must react: " + t + "/" + role);
				}
			}
		}
		// 4. 半径 12〜24
		for (PrankType t : PrankType.values()) {
			for (float in : new float[] {0.5F, 1F, 2F, 3F}) {
				double r = ReactionRules.radius(t, in);
				check(r >= 12 && r <= 24, "radius " + t + " " + r);
			}
		}
		// 5. 各 Reaction が少なくとも1つの出来事・役の組合せで発生する
		java.util.EnumSet<Reaction> seen = java.util.EnumSet.noneOf(Reaction.class);
		for (PrankType t : PrankType.values()) {
			if (t.reaction) continue;
			for (NpcRole role : NpcRole.values()) {
				for (int i = 0; i < 300; i++) {
					for (boolean v : new boolean[] {false, true}) {
						ReactionRules.Decision d = ReactionRules.decide(t, role, v, 3, 16, rnd);
						if (d == null) continue;
						seen.add(d.first());
						if (d.then() != null) seen.add(d.then());
					}
				}
			}
		}
		for (Reaction r : Reaction.values()) check(seen.contains(r), "reaction never produced: " + r);
		// 6. Reaction -> PrankType
		check(ReactionRules.prankOf(Reaction.STARTLED) == PrankType.NPC_STARTLED, "prank startled");
		check(ReactionRules.prankOf(Reaction.EMBARRASSED) == PrankType.NPC_EMBARRASSED, "prank emb");
		check(ReactionRules.prankOf(Reaction.LAUGH) == PrankType.NPC_LAUGH, "prank laugh");
		check(ReactionRules.prankOf(Reaction.ANGRY) == PrankType.NPC_ANGRY, "prank angry");
		check(ReactionRules.prankOf(Reaction.CHASE) == PrankType.NPC_CHASE, "prank chase");
		check(ReactionRules.prankOf(Reaction.SCOLD) == PrankType.TEACHER_SCOLD, "prank scold");
		check(ReactionRules.prankOf(Reaction.SLIP_FALL) == PrankType.NPC_FALL, "prank fall");
		for (Reaction r : Reaction.values()) {
			PrankType p = ReactionRules.prankOf(r);
			check(p == null || p.reaction, "prankOf must yield reaction==true type: " + r);
		}
		// 7. adapt: 店員でない人は CHASE しない
		check(ReactionRules.adapt(NpcRole.SHOPPER, Reaction.CHASE) == Reaction.ANGRY, "adapt chase");
		check(ReactionRules.adapt(NpcRole.SECURITY, Reaction.CHASE) == Reaction.CHASE, "adapt chase sec");
		check(ReactionRules.adapt(NpcRole.TEACHER, Reaction.SCOLD) == Reaction.SCOLD, "adapt scold");
		// 7b. 新しい役の CHASE/SCOLD の担当
		for (NpcRole r : new NpcRole[] {NpcRole.CONVENIENCE_CLERK, NpcRole.WAITER, NpcRole.ARCADE_STAFF, NpcRole.THEATER_STAFF, NpcRole.STATION_STAFF})
			check(ReactionRules.adapt(r, Reaction.CHASE) == Reaction.CHASE && ReactionRules.adapt(r, Reaction.CALL_SECURITY) == Reaction.CALL_SECURITY, "staff chase " + r);
		for (NpcRole r : new NpcRole[] {NpcRole.LIBRARIAN, NpcRole.PE_TEACHER})
			check(ReactionRules.adapt(r, Reaction.SCOLD) == Reaction.SCOLD, "scold " + r);
		for (NpcRole r : new NpcRole[] {NpcRole.STUDENT, NpcRole.PARK_VISITOR}) {
			check(ReactionRules.adapt(r, Reaction.CHASE) == Reaction.ANGRY, "no chase " + r);
			check(ReactionRules.adapt(r, Reaction.SCOLD) == Reaction.ANGRY, "no scold " + r);
		}
		// 7c. 舞台系の反応の例
		for (int i = 0; i < 200; i++) {
			var d = ReactionRules.decide(PrankType.LIBRARY_NOISE, NpcRole.SHOPPER, false, 3, 14, new Random(i));
			check(d == null || d.first() == Reaction.ANGRY || d.first() == Reaction.STARTLED, "library noise customer");
			var m = ReactionRules.decide(PrankType.MOVIE_DISTURB, NpcRole.PARK_VISITOR, false, 3, 14, new Random(i));
			check(m == null || m.first() == Reaction.ANGRY || m.first() == Reaction.STARTLED, "movie disturb customer");
			var f = ReactionRules.decide(PrankType.FOUNTAIN_GEYSER, NpcRole.PARK_VISITOR, false, 3, 16, new Random(i));
			check(f == null || f.first() == Reaction.LAUGH || f.first() == Reaction.FLEE || f.first() == Reaction.STARTLED, "fountain park");
		}
		boolean libScold = false;
		for (int i = 0; i < 50; i++) {
			var d = ReactionRules.decide(PrankType.LIBRARY_NOISE, NpcRole.LIBRARIAN, false, 1, 14, new Random(i));
			libScold |= d != null && d.then() == Reaction.SCOLD;
		}
		check(libScold, "librarian scolds");
		// 7d. 隠れ・変装中は追わない
		java.util.UUID u = java.util.UUID.randomUUID();
		check(ReactionRules.canPursue(NpcRole.SECURITY, u), "pursue normal");
		dev.meiwaku.core.PlayerStatus.setHidden(u, true);
		check(!ReactionRules.canPursue(NpcRole.TEACHER, u) && !ReactionRules.canPursue(NpcRole.SECURITY, u), "hidden not pursued");
		dev.meiwaku.core.PlayerStatus.setHidden(u, false);
		dev.meiwaku.core.PlayerStatus.setDisguise(u, "CLERK");
		check(!ReactionRules.canPursue(NpcRole.CLERK, u) && !ReactionRules.canPursue(NpcRole.SECURITY, u) && !ReactionRules.canPursue(NpcRole.WAITER, u), "disguised not pursued by staff");
		check(ReactionRules.canPursue(NpcRole.TEACHER, u), "teacher still scolds disguised");
		dev.meiwaku.core.PlayerStatus.setDisguise(u, null);
		// 7e. 倒れた NPC: 10秒で起き上がらせ、30秒動けなければ消す。普通に立っていれば何も起きない
		var lw = new dev.meiwaku.npc.logic.LyingWatch();
		boolean stood = false, vanished = false;
		for (int t = 1; t <= 700 && !vanished; t++) {
			var a = lw.tick(true, false);
			if (a == dev.meiwaku.npc.logic.LyingWatch.Action.STAND_UP) { stood = true; check(t >= 200, "stand up too early " + t); }
			if (a == dev.meiwaku.npc.logic.LyingWatch.Action.VANISH) { vanished = true; check(t == 600, "vanish at " + t); }
		}
		check(stood && vanished, "stuck lying: stand up then vanish");
		lw = new dev.meiwaku.npc.logic.LyingWatch();
		for (int t = 0; t < 100; t++) lw.tick(true, false);
		for (int t = 0; t < 2000; t++) check(lw.tick(false, false) == dev.meiwaku.npc.logic.LyingWatch.Action.NONE, "recovered NPC left alone");
		lw = new dev.meiwaku.npc.logic.LyingWatch();
		for (int t = 0; t < 3000; t++) check(lw.tick(true, t % 100 == 0) == dev.meiwaku.npc.logic.LyingWatch.Action.NONE, "moving NPC never vanishes");
		// 7f. 車の待ち: NPC には避けてもらい、解けなければ無視して走る。前の車は10秒で無視。プレイヤーの前では待ち続ける
		var cw = new dev.meiwaku.npc.logic.CarWait();
		int asks = 0; boolean ign = false;
		for (int t = 1; t <= 400 && !ign; t++) {
			var a = cw.tick("npc1", dev.meiwaku.npc.logic.CarWait.Kind.NPC, true);
			if (a == dev.meiwaku.npc.logic.CarWait.Action.ASK_NPC_MOVE) { asks++; check(t >= 200, "ask too early"); }
			if (a == dev.meiwaku.npc.logic.CarWait.Action.IGNORE) { ign = true; check(t == 400, "ignore npc at " + t); }
		}
		check(asks >= 1 && ign, "npc wait: asked then ignored");
		cw = new dev.meiwaku.npc.logic.CarWait();
		ign = false;
		for (int t = 1; t <= 300 && !ign; t++) ign = cw.tick("carA", dev.meiwaku.npc.logic.CarWait.Kind.CAR, true) == dev.meiwaku.npc.logic.CarWait.Action.IGNORE;
		check(ign, "car wait ring resolves");
		cw = new dev.meiwaku.npc.logic.CarWait();
		for (int t = 0; t < 5000; t++) check(cw.tick("p", dev.meiwaku.npc.logic.CarWait.Kind.PLAYER, true) == dev.meiwaku.npc.logic.CarWait.Action.NONE, "player: wait forever");
		cw = new dev.meiwaku.npc.logic.CarWait();
		for (int t = 0; t < 150; t++) cw.tick("npc1", dev.meiwaku.npc.logic.CarWait.Kind.NPC, true);
		check(cw.tick("npc1", dev.meiwaku.npc.logic.CarWait.Kind.NPC, false) == dev.meiwaku.npc.logic.CarWait.Action.NONE && cw.waited() == 0, "wait resets when moving");
		// 7g. 良いこと: 周りの NPC は好意的（LAUGH）で驚かない。お礼・頼みのセリフは5個以上
		for (PrankType t : new PrankType[] {PrankType.TRASH_PICKUP, PrankType.HELP_NPC, PrankType.CLEANUP}) {
			check(ReactionRules.isGood(t), "isGood " + t);
			for (NpcRole role : NpcRole.values()) {
				for (int i = 0; i < 100; i++) {
					for (boolean v : new boolean[] {false, true}) {
						var d = ReactionRules.decide(t, role, v, 3, 12, rnd);
						check(d == null ? !v : (d.first() == Reaction.LAUGH && d.then() == null), "good deed -> laugh only: " + t + "/" + role);
					}
				}
			}
		}
		check(!ReactionRules.isGood(PrankType.SLIP), "slip is not good");
		check(NpcLines.PRAISE.length >= 5 && NpcLines.ASK_LOST.length >= 5 && NpcLines.ASK_DELIVER.length >= 5
			&& NpcLines.ASK_GUIDE.length >= 5 && NpcLines.REMIND.length >= 5 && NpcLines.REQUEST_FAIL.length >= 5, "favor lines >= 5");
		for (NpcRole role : NpcRole.values()) {
			var tp = NpcLines.thanksPool(role);
			check(tp.size() >= 5 && tp.stream().distinct().count() == tp.size(), "thanks pool " + role);
			for (String l : tp) check(l.length() <= 24, "thanks too long: " + l);
		}
		// 8. スキンパス
		for (NpcRole role : NpcRole.values()) {
			check(NpcSkins.count(role) >= 3, "skins >=3 " + role);
			check(NpcSkins.path(role, -1).startsWith("textures/entity/npc/"), "skin path");
		}
		System.out.println(fail == 0 ? "ALL OK" : ("FAILED " + fail));
		if (fail != 0) System.exit(1);
	}
}
