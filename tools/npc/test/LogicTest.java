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
		// 8. スキンパス
		for (NpcRole role : NpcRole.values()) {
			check(NpcSkins.count(role) >= 3, "skins >=3 " + role);
			check(NpcSkins.path(role, -1).startsWith("textures/entity/npc/"), "skin path");
		}
		System.out.println(fail == 0 ? "ALL OK" : ("FAILED " + fail));
		if (fail != 0) System.exit(1);
	}
}
