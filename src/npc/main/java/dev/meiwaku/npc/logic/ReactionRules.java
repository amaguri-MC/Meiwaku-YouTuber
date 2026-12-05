package dev.meiwaku.npc.logic;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import java.util.Random;

/**
 * 「どの出来事に、どの役が、どう反応するか」の表（MC 非依存）。
 * type.reaction==true の出来事（NPC_* など）には何も返さない＝反応が反応を呼ぶ無限連鎖が起きない。
 */
public final class ReactionRules {
	/** first をすぐ、then を thenDelay tick 後に。then は null 可。 */
	public record Decision(Reaction first, Reaction then, int thenDelay) {
		static Decision of(Reaction first) { return new Decision(first, null, 0); }
		static Decision of(Reaction first, Reaction then, int delay) { return new Decision(first, then, delay); }
	}

	/** 出来事の分類。 */
	enum Kind { SCARE, LOUD, MESS, WRECK, EMBARRASS, FALL, CRASH, RIDE }

	/** 良いこと（flame がマイナスの好感度系）。周りの NPC は好意的に反応する。 */
	public static boolean isGood(PrankType t) {
		return t == PrankType.TRASH_PICKUP || t == PrankType.HELP_NPC || t == PrankType.CLEANUP;
	}

	static Kind kind(PrankType t) {
		return switch (t) {
			case TRASH_PICKUP, HELP_NPC, CLEANUP -> null;
			case FAKE_SPIDER, CONFETTI, COLA_ROCKET, DRONE_CRASH, CARDBOARD_SNEAK -> Kind.SCARE;
			case AIRHORN, MEGAPHONE, BROADCAST_JACK, ALARM_CLOCK, SMOKE_PANIC, LIBRARY_NOISE, MOVIE_DISTURB, PUNCH_RECORD -> Kind.LOUD;
			case COLA_GEYSER, PAINT_SPLAT, EXTINGUISHER_JET, PRODUCT_SCATTER, FOUNTAIN_GEYSER, DRINK_BAR_MIX, MEDAL_SPILL -> Kind.MESS;
			case SHELF_COLLAPSE, FURNITURE_BREAK, OFFICE_CHAOS, ELEVATOR_ALL_FLOORS, DISGUISE, ARCADE_SHAKE -> Kind.WRECK;
			case WHOOPEE_SIT -> Kind.EMBARRASS;
			case SLIP, SLIME_SLIP -> Kind.FALL;
			case CART_CRASH -> Kind.CRASH;
			case CART_RIDE, FURNITURE_JUMP, CHAIR_RACE, CHAIR_SPIN, DRONE_SHOT, AUTO_DOOR_SPAM, CALL_BUTTON_SPAM, GYM_STUNT, TRAIN_RIDE, TICKET_GATE_JAM -> Kind.RIDE;
			default -> t.reaction ? null : Kind.SCARE; // reaction==true は無反応。未知の新種は驚き扱い（他担当が型を足しても無視しない）
		};
	}

	/** 反応する半径（ブロック）。大きい出来事ほど広い。12〜24。 */
	public static double radius(PrankType t, float intensity) {
		double base = switch (t) {
			case SHELF_COLLAPSE, MEGAPHONE, AIRHORN, FURNITURE_BREAK, BROADCAST_JACK, ALARM_CLOCK, SMOKE_PANIC -> 20;
			case COLA_ROCKET, CART_CRASH, OFFICE_CHAOS, EXTINGUISHER_JET -> 18;
			case COLA_GEYSER, WHOOPEE_SIT, PRODUCT_SCATTER, PAINT_SPLAT, FURNITURE_JUMP, SLIP, LIBRARY_NOISE, MOVIE_DISTURB -> 14;
			case FOUNTAIN_GEYSER, MEDAL_SPILL, ARCADE_SHAKE -> 16;
			default -> 12;
		};
		double r = base * Math.sqrt(Math.max(0.5, intensity));
		return Math.max(12.0, Math.min(24.0, r));
	}

	/** 店員系（追いかける／警備員を呼ぶ）。 */
	public static boolean isStoreStaff(NpcRole r) {
		return switch (r) {
			case CLERK, FURNITURE_STAFF, CONVENIENCE_CLERK, WAITER, ARCADE_STAFF, THEATER_STAFF, STATION_STAFF -> true;
			default -> false;
		};
	}

	public static boolean isChaser(NpcRole r) {
		return isStoreStaff(r) || r == NpcRole.SECURITY;
	}

	public static boolean isScolder(NpcRole r) {
		return r == NpcRole.TEACHER || r == NpcRole.PRINCIPAL || r == NpcRole.LIBRARIAN || r == NpcRole.PE_TEACHER;
	}

	/** 既存の反応表を使い回すための基本の役（新しい役は近い既存の役として扱う）。 */
	static NpcRole base(NpcRole r) {
		if (isStoreStaff(r)) return r == NpcRole.FURNITURE_STAFF ? r : NpcRole.CLERK;
		if (r == NpcRole.LIBRARIAN || r == NpcRole.PE_TEACHER) return NpcRole.TEACHER;
		if (r == NpcRole.STUDENT || r == NpcRole.PARK_VISITOR) return NpcRole.SHOPPER;
		return r;
	}

	/** 隠れている（段ボール）プレイヤーは追跡・確保・説教の対象外。店員に変装中は店員・警備員が追わない。 */
	public static boolean canPursue(NpcRole role, java.util.UUID player) {
		if (player == null) return false;
		if (dev.meiwaku.core.PlayerStatus.isHidden(player)) return false;
		if (isChaser(role) && "CLERK".equals(dev.meiwaku.core.PlayerStatus.disguise(player))) return false;
		return true;
	}

	/** 役ごとに使えない反応を、使える反応に置き換える（店員でない人が CHASE など）。 */
	public static Reaction adapt(NpcRole role, Reaction r) {
		return switch (r) {
			case CHASE -> isChaser(role) ? r : Reaction.ANGRY;
			case SCOLD -> isScolder(role) || role == NpcRole.BOSS ? r : Reaction.ANGRY;
			case CALL_SECURITY -> isStoreStaff(role) ? r : Reaction.ANGRY;
			default -> r;
		};
	}

	/**
	 * @param victim 当事者（その NPC が victim）か
	 * @param dist   出来事からの距離
	 * @return 反応しないなら null
	 */
	public static Decision decide(PrankType type, NpcRole role, boolean victim, double dist, double radius, Random rnd) {
		if (type.reaction) return null; // 無限連鎖防止
		if (isGood(type)) { // 良いこと: 驚かず好意的に（LAUGH を流用。セリフは NpcEntity が好意的なものに切り替える）
			if (!victim && rnd.nextDouble() > (dist < radius * 0.6 ? 1.0 : 0.65)) return null;
			return Decision.of(Reaction.LAUGH);
		}
		Kind kind = kind(type);
		if (kind == null) return null;
		if (!victim) {
			double gate = dist < radius * 0.6 ? 1.0 : 0.65; // 遠いほど気づかないことがある
			if (rnd.nextDouble() > gate) return null;
		}
		if (victim) return decideVictim(kind, base(role), rnd);
		Decision v = venue(type, role, rnd);
		if (v != NONE) return v;
		Decision d = decideBystander(kind, base(role), dist, rnd);
		return d == null ? null : softenCustomer(role, d, rnd);
	}

	private static final Decision NONE = new Decision(null, null, 0);

	/** 学生・公園の人は逃げ出さず笑う・驚く中心にする。 */
	private static Decision softenCustomer(NpcRole role, Decision d, Random rnd) {
		if (role != NpcRole.STUDENT && role != NpcRole.PARK_VISITOR) return d;
		if (d.first() == Reaction.FLEE) return Decision.of(rnd.nextBoolean() ? Reaction.LAUGH : Reaction.STARTLED);
		return d;
	}

	private static boolean customer(NpcRole r) {
		return !isChaser(r) && !isScolder(r) && r != NpcRole.BOSS && r != NpcRole.PRINCIPAL;
	}

	/** 舞台系の出来事ごとの反応（NONE なら通常の表を使う）。null は反応しない。 */
	private static Decision venue(PrankType type, NpcRole role, Random rnd) {
		float x = rnd.nextFloat();
		switch (type) {
			case LIBRARY_NOISE:
				if (role == NpcRole.LIBRARIAN) return Decision.of(Reaction.ANGRY, Reaction.SCOLD, 20);
				if (role == NpcRole.SECURITY) return x < 0.4F ? Decision.of(Reaction.ANGRY, Reaction.CHASE, 30) : Decision.of(Reaction.ANGRY);
				if (isStoreStaff(role)) return Decision.of(Reaction.ANGRY);
				return x < 0.75F ? Decision.of(Reaction.ANGRY) : Decision.of(Reaction.STARTLED);
			case MOVIE_DISTURB:
				if (role == NpcRole.THEATER_STAFF) return Decision.of(Reaction.ANGRY, Reaction.CHASE, 25);
				if (role == NpcRole.SECURITY) return Decision.of(Reaction.STARTLED, Reaction.CHASE, 20);
				if (isStoreStaff(role)) return Decision.of(Reaction.ANGRY, Reaction.CALL_SECURITY, 30);
				if (isScolder(role)) return Decision.of(Reaction.ANGRY, Reaction.SCOLD, 25);
				return x < 0.8F ? Decision.of(Reaction.ANGRY) : Decision.of(Reaction.STARTLED);
			case FOUNTAIN_GEYSER:
				if (role == NpcRole.PARK_VISITOR) return x < 0.55F ? Decision.of(Reaction.LAUGH) : (x < 0.85F ? Decision.of(Reaction.FLEE) : Decision.of(Reaction.STARTLED, Reaction.LAUGH, 35));
				if (customer(role)) return x < 0.5F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
				return NONE;
			case PUNCH_RECORD:
				if (isChaser(role) || isScolder(role)) return x < 0.4F ? Decision.of(Reaction.LAUGH) : null;
				return x < 0.6F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
			case GYM_STUNT:
				if (role == NpcRole.PE_TEACHER) return Decision.of(Reaction.STARTLED, Reaction.SCOLD, 22);
				if (role == NpcRole.STUDENT) return x < 0.7F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
				if (isScolder(role)) return Decision.of(Reaction.STARTLED, Reaction.SCOLD, 20);
				return x < 0.5F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
			default:
				return NONE;
		}
	}

	private static boolean stern(NpcRole r) {
		return isStoreStaff(r) || r == NpcRole.BOSS || r == NpcRole.TEACHER || r == NpcRole.PRINCIPAL || r == NpcRole.SECURITY;
	}

	private static Decision decideVictim(Kind kind, NpcRole role, Random rnd) {
		switch (kind) {
			case EMBARRASS:
				return Decision.of(Reaction.EMBARRASSED);
			case FALL:
				return stern(role) && rnd.nextFloat() < 0.4F ? Decision.of(Reaction.SLIP_FALL, Reaction.ANGRY, 50) : Decision.of(Reaction.SLIP_FALL);
			case CRASH:
				return Decision.of(Reaction.SLIP_FALL, stern(role) ? Reaction.ANGRY : Reaction.STARTLED, 55);
			case SCARE:
			case LOUD:
				return stern(role) && rnd.nextFloat() < 0.5F ? Decision.of(Reaction.STARTLED, Reaction.ANGRY, 25) : Decision.of(Reaction.STARTLED);
			case MESS:
			case WRECK:
			case RIDE:
			default:
				return Decision.of(Reaction.STARTLED, followUp(role, rnd), 22);
		}
	}

	/** 当事者になった後の怒り方（役で変わる）。 */
	private static Reaction followUp(NpcRole role, Random rnd) {
		return switch (role) {
			case CLERK, FURNITURE_STAFF -> rnd.nextBoolean() ? Reaction.CHASE : Reaction.CALL_SECURITY;
			case SECURITY -> Reaction.CHASE;
			case TEACHER, PRINCIPAL -> Reaction.SCOLD;
			case SHOPPER, PEDESTRIAN -> rnd.nextFloat() < 0.5F ? Reaction.FLEE : Reaction.ANGRY;
			default -> Reaction.ANGRY;
		};
	}

	private static Decision decideBystander(Kind kind, NpcRole role, double dist, Random rnd) {
		float x = rnd.nextFloat();
		boolean near = dist < 10.0;
		switch (kind) {
			case EMBARRASS:
				if (role == NpcRole.SECURITY || role == NpcRole.TEACHER || role == NpcRole.PRINCIPAL || role == NpcRole.BOSS)
					return x < 0.6F ? Decision.of(Reaction.LAUGH) : null;
				return x < 0.9F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
			case FALL:
				return x < 0.75F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.STARTLED);
			case CRASH:
				return x < 0.7F ? Decision.of(Reaction.STARTLED, stern(role) ? Reaction.ANGRY : Reaction.LAUGH, 40) : Decision.of(Reaction.FLEE);
			case SCARE:
				return switch (role) {
					case SHOPPER, PEDESTRIAN, OFFICE_WORKER -> x < 0.65F ? Decision.of(Reaction.STARTLED, Reaction.LAUGH, 40) : Decision.of(Reaction.LAUGH);
					case BOSS -> Decision.of(Reaction.STARTLED, Reaction.ANGRY, 25);
					case TEACHER, PRINCIPAL -> x < 0.5F ? Decision.of(Reaction.STARTLED, Reaction.SCOLD, 25) : Decision.of(Reaction.STARTLED);
					default -> x < 0.3F ? Decision.of(Reaction.STARTLED, Reaction.ANGRY, 25) : Decision.of(Reaction.STARTLED);
				};
			case LOUD:
				return switch (role) {
					case SECURITY -> x < 0.6F ? Decision.of(Reaction.STARTLED, Reaction.CHASE, 20) : Decision.of(Reaction.ANGRY);
					case TEACHER, PRINCIPAL -> Decision.of(Reaction.STARTLED, Reaction.SCOLD, 22);
					case BOSS -> Decision.of(Reaction.STARTLED, Reaction.ANGRY, 22);
					case CLERK, FURNITURE_STAFF -> Decision.of(Reaction.STARTLED, Reaction.CALL_SECURITY, 30);
					case PEDESTRIAN, SHOPPER -> x < 0.7F ? Decision.of(Reaction.STARTLED) : Decision.of(Reaction.FLEE);
					default -> Decision.of(Reaction.STARTLED);
				};
			case MESS:
			case WRECK:
			case RIDE:
			default:
				return bystanderDisruption(kind, role, near, x);
		}
	}

	private static Decision bystanderDisruption(Kind kind, NpcRole role, boolean near, float x) {
		boolean big = kind == Kind.WRECK;
		boolean small = kind == Kind.RIDE;
		return switch (role) {
			case CLERK, FURNITURE_STAFF -> {
				if (small) yield x < 0.5F ? Decision.of(Reaction.ANGRY) : Decision.of(Reaction.CALL_SECURITY);
				if (near) yield x < 0.55F ? Decision.of(Reaction.ANGRY, Reaction.CHASE, 30) : Decision.of(Reaction.STARTLED, Reaction.CALL_SECURITY, 25);
				yield x < 0.7F ? Decision.of(Reaction.CALL_SECURITY) : Decision.of(Reaction.ANGRY);
			}
			case SECURITY -> small && x < 0.4F ? Decision.of(Reaction.ANGRY) : Decision.of(Reaction.STARTLED, Reaction.CHASE, 15);
			case TEACHER, PRINCIPAL -> Decision.of(Reaction.STARTLED, Reaction.SCOLD, 18);
			case BOSS -> Decision.of(Reaction.ANGRY, big ? Reaction.SCOLD : null, 35);
			case OFFICE_WORKER -> x < 0.6F ? Decision.of(Reaction.STARTLED) : (x < 0.85F ? Decision.of(Reaction.LAUGH) : Decision.of(Reaction.FLEE));
			default -> { // SHOPPER, PEDESTRIAN
				if (small) yield x < 0.5F ? Decision.of(Reaction.LAUGH) : (x < 0.85F ? Decision.of(Reaction.STARTLED) : null);
				if (big) yield x < 0.5F ? Decision.of(Reaction.STARTLED, Reaction.FLEE, 30) : (x < 0.8F ? Decision.of(Reaction.FLEE) : Decision.of(Reaction.LAUGH));
				yield x < 0.4F ? Decision.of(Reaction.LAUGH) : (x < 0.8F ? Decision.of(Reaction.STARTLED) : Decision.of(Reaction.FLEE));
			}
		};
	}

	/** Reaction -> 発火する PrankType（無ければ null）。NpcEntity が使う。 */
	public static PrankType prankOf(Reaction r) {
		return switch (r) {
			case STARTLED -> PrankType.NPC_STARTLED;
			case EMBARRASSED -> PrankType.NPC_EMBARRASSED;
			case LAUGH -> PrankType.NPC_LAUGH;
			case ANGRY -> PrankType.NPC_ANGRY;
			case CHASE -> PrankType.NPC_CHASE;
			case SCOLD -> PrankType.TEACHER_SCOLD;
			case SLIP_FALL -> PrankType.NPC_FALL;
			case CALL_SECURITY, FLEE -> null; // 呼ばれた警備員の CHASE が NPC_CHASE を出す
		};
	}

	private ReactionRules() {}
}
