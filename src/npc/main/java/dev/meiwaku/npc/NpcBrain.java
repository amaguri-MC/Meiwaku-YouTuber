package dev.meiwaku.npc;

import dev.meiwaku.core.api.MapApi;
import dev.meiwaku.core.api.SeatApi;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.npc.logic.NpcLines;
import dev.meiwaku.npc.logic.ReactionRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * NPC の頭脳（サーバー側）。ふだんの行動（歩く・棚を見る・座る・仕事）と、
 * 反応で始まる行動（追跡・つまみ出し・説教・逃走・転倒）を状態機械で動かす。
 */
final class NpcBrain {
	enum Task { IDLE, MOVE, STAND, SIT, CHASE, SCOLD_GO, SCOLD, FLEE, DOWN, GUIDE }

	private final NpcEntity npc;
	private final Random rnd = new Random();

	private Task task = Task.IDLE;
	private int timer;
	private int thinkDelay;

	// MOVE
	private Vec3 dest;
	private int moveLimit;
	private int stuckChecks;
	private Vec3 lastCheckPos;
	private Task afterTask;
	private int afterTicks;
	private BlockPos afterFocus;
	private boolean afterWork;
	private BlockPos afterSeat;

	// STAND / SIT
	private BlockPos focus;
	private Entity lookEntity;
	private boolean working;
	private BlockPos seat;
	private BlockPos mySeat;
	private boolean onBreak;
	private final Set<BlockPos> badSeats = new HashSet<>();

	// CHASE / SCOLD
	private UUID target;
	private int lostSight;
	private int closeTicks;
	private List<String> scoldLines = new ArrayList<>();
	private long lastChaseTick = -10000;

	private NpcWorld.Scan scan;
	private int scanAge;

	NpcBrain(NpcEntity npc) {
		this.npc = npc;
		this.thinkDelay = 10 + rnd.nextInt(60);
		this.scanAge = 600 + rnd.nextInt(300); // 最初に必ず調べる
	}

	boolean isBusy() {
		return task == Task.CHASE || task == Task.SCOLD_GO || task == Task.SCOLD || task == Task.DOWN || task == Task.GUIDE;
	}

	boolean isDown() { return task == Task.DOWN; }

	BlockPos mySeat() { return mySeat; }

	// ------------------------------------------------------------------ メインループ

	void tick(ServerLevel level) {
		scanAge++;
		switch (task) {
			case IDLE -> { if (--thinkDelay <= 0) pickActivity(level); }
			case MOVE -> tickMove(level);
			case STAND -> tickStand();
			case SIT -> tickSit(level);
			case CHASE -> tickChase(level);
			case SCOLD_GO, SCOLD -> tickScold(level);
			case FLEE -> tickFlee();
			case DOWN -> tickDown();
			case GUIDE -> tickGuide(level);
		}
		if (npc.role() == NpcRole.SECURITY && task != Task.CHASE && task != Task.DOWN && npc.tickCount % 10 == 0) {
			checkBans(level);
		}
	}

	private void idle(int ticks) {
		task = Task.IDLE;
		thinkDelay = Math.max(1, ticks);
		focus = null;
		lookEntity = null;
		working = false;
	}

	// ------------------------------------------------------------------ 移動

	private void startMove(BlockPos stand, double speed, Task after, int afterTicks, BlockPos focus, boolean work) {
		if (npc.level() instanceof ServerLevel lv && NpcWorld.onLane(lv, stand)) { // 目的地が車道ならやめる
			idle(30 + rnd.nextInt(40));
			return;
		}
		Vec3 p = Vec3.atBottomCenterOf(stand);
		if (!npc.getNavigation().moveTo(p.x, p.y, p.z, speed)) {
			idle(30 + rnd.nextInt(40));
			return;
		}
		task = Task.MOVE;
		dest = p;
		moveLimit = 20 * 35;
		stuckChecks = 0;
		lastCheckPos = npc.position();
		afterTask = after;
		this.afterTicks = afterTicks;
		afterFocus = focus;
		afterWork = work;
	}

	private void tickMove(ServerLevel level) {
		if (--moveLimit <= 0) { npc.getNavigation().stop(); idle(30); return; }
		if (npc.tickCount % 20 == 0) {
			if (npc.position().distanceToSqr(lastCheckPos) < 0.04) stuckChecks++; else stuckChecks = 0;
			lastCheckPos = npc.position();
			if (stuckChecks >= 3) { npc.getNavigation().stop(); idle(40); return; }
		}
		if (!npc.getNavigation().isDone()) return;
		// 到着（経路が終わった）
		double dx = dest.x - npc.getX();
		double dz = dest.z - npc.getZ();
		boolean near = dx * dx + dz * dz <= 3.0 * 3.0 && Math.abs(dest.y - npc.getY()) < 2.5;
		Task a = afterTask;
		afterTask = null;
		if (!near) { idle(30 + rnd.nextInt(30)); return; }
		if (a == Task.STAND) beginStand(afterFocus, afterTicks, afterWork);
		else if (a == Task.SIT) trySit(level, afterSeat, afterTicks, afterWork);
		else idle(20);
	}

	// ------------------------------------------------------------------ 立ち止まる・仕事

	private void beginStand(BlockPos focus, int ticks, boolean work) {
		task = Task.STAND;
		timer = ticks;
		this.focus = focus;
		this.working = work;
		npc.getNavigation().stop();
	}

	private void tickStand() {
		if (lookEntity != null && lookEntity.isAlive()) {
			npc.getLookControl().setLookAt(lookEntity);
		} else if (focus != null) {
			npc.getLookControl().setLookAt(focus.getX() + 0.5, focus.getY() + 0.6, focus.getZ() + 0.5);
		} else if (npc.tickCount % 50 == 0) {
			double a = rnd.nextDouble() * Math.PI * 2;
			npc.getLookControl().setLookAt(npc.getX() + Math.cos(a) * 4, npc.getEyeY() - 0.2 + rnd.nextDouble() * 0.6, npc.getZ() + Math.sin(a) * 4);
		}
		if (working && timer % 26 == 0) npc.swing(InteractionHand.MAIN_HAND); // 品出し・作業の手の動き
		if (--timer <= 0) idle(10 + rnd.nextInt(40));
	}

	/** 反応が始まった時、いまの行動をやめてその場で ticks だけ立ち止まる（座っていたら立つ）。 */
	void stopForReaction(Entity look, int ticks) {
		ServerLevel level = npc.level() instanceof ServerLevel sl ? sl : null;
		if (task == Task.SIT && level != null) standUp(level);
		npc.getNavigation().stop();
		afterTask = null;
		task = Task.STAND;
		timer = ticks;
		focus = null;
		working = false;
		lookEntity = look;
		if (look != null) npc.getLookControl().setLookAt(look);
	}

	private void interruptAll() {
		npc.setFlag(NpcEntity.F_FALLEN, false);
		if (npc.level() instanceof ServerLevel level && task == Task.SIT) standUp(level);
		npc.getNavigation().stop();
		afterTask = null;
		focus = null;
		lookEntity = null;
		working = false;
	}

	// ------------------------------------------------------------------ 座る

	private void trySit(ServerLevel level, BlockPos seatPos, int ticks, boolean work) {
		SeatApi api = SeatApi.get();
		if (api == null || seatPos == null || api.isOccupied(level, seatPos)) { idle(40); return; }
		if (api.sit(level, seatPos, npc)) {
			seat = seatPos;
			npc.setFlag(NpcEntity.F_SITTING, true);
			npc.getNavigation().stop();
			if (npc.isBlushing()) {
				// ブーブークッションだった: props が sit() の中で EMBARRASSED を呼んでいる。飛び上がって立つ
				standUp(level);
				task = Task.STAND;
				timer = 60;
				focus = null;
				lookEntity = null;
				working = false;
				return;
			}
			task = Task.SIT;
			timer = ticks;
			working = work;
		} else {
			badSeats.add(seatPos);
			idle(40);
		}
	}

	private void tickSit(ServerLevel level) {
		if (!npc.isPassenger()) { // 誰かに降ろされた
			npc.setFlag(NpcEntity.F_SITTING, false);
			seat = null;
			idle(40 + rnd.nextInt(60));
			return;
		}
		if (working && npc.tickCount % 34 == 0) npc.swing(InteractionHand.MAIN_HAND); // デスクワーク
		if (npc.tickCount % 90 == 0) { // 時々きょろきょろ
			double a = rnd.nextDouble() * Math.PI * 2;
			npc.getLookControl().setLookAt(npc.getX() + Math.cos(a) * 3, npc.getEyeY() - 0.3, npc.getZ() + Math.sin(a) * 3);
		}
		if (--timer <= 0) {
			standUp(level);
			idle(20 + rnd.nextInt(60));
		}
	}

	private void standUp(ServerLevel level) {
		BlockPos s = seat;
		npc.stopRiding();
		npc.setFlag(NpcEntity.F_SITTING, false);
		if (s != null) {
			BlockPos exit = NpcWorld.exitNear(level, s, rnd);
			if (exit != null) npc.teleportTo(exit.getX() + 0.5, exit.getY(), exit.getZ() + 0.5);
		}
		seat = null;
		if (task == Task.SIT) task = Task.IDLE;
	}

	boolean isSitting() { return task == Task.SIT; }

	// ------------------------------------------------------------------ ふだんの行動の選択

	private NpcWorld.Scan scan(ServerLevel level) {
		if (scan == null || scanAge > 600) {
			scan = NpcWorld.scan(level, npc.home(), npc.homeRadius());
			scanAge = rnd.nextInt(200);
		}
		return scan;
	}

	private void pickActivity(ServerLevel level) {
		NpcRole role = npc.role();
		BlockPos home = npc.home();
		// 流されて家から遠いなら戻る
		double far = npc.homeRadius() + 5;
		if (npc.blockPosition().distSqr(home) > far * far) {
			BlockPos back = NpcWorld.findStandable(level, home, 3, 4);
			if (back != null) { startMove(back, 0.8, Task.STAND, 20, null, false); return; }
		}
		if (NpcWorld.onLane(level, npc.blockPosition())) { leaveLane(level, 6); return; } // 車道に立っていたら歩道へ
		NpcWorld.Scan s = scan(level);
		switch (role) {
			case SHOPPER -> shopper(level, s);
			case CLERK -> clerk(level, s);
			case FURNITURE_STAFF -> furnitureStaff(level, s);
			case SECURITY -> patrol(level);
			case OFFICE_WORKER, BOSS -> office(level, s);
			case TEACHER, PRINCIPAL -> teacher(level, s);
			case CONVENIENCE_CLERK -> counterStaff(level, s, s.counters, 0.5F);
			case THEATER_STAFF -> theaterStaff(level, s);
			case WAITER -> waiter(level, s);
			case LIBRARIAN -> librarian(level, s);
			case STUDENT -> student(level, s);
			case PE_TEACHER -> peTeacher(level, s);
			case STATION_STAFF -> stationStaff(level, s);
			case ARCADE_STAFF -> arcadeStaff(level, s);
			case PARK_VISITOR -> parkVisitor(level, s);
			default -> wander(level, 20, 100, 0.6);
		}
	}

	private void wander(ServerLevel level, int minStand, int maxStand, double speed) {
		BlockPos p = NpcWorld.randomStandable(level, npc.home(), npc.homeRadius(), rnd, 8);
		if (p == null) { idle(40); return; }
		startMove(p, speed + rnd.nextDouble() * 0.1, Task.STAND, minStand + rnd.nextInt(Math.max(1, maxStand - minStand)), null, false);
	}

	/** 棚の前に行って見る（work なら品出し）。棚が無ければ false。 */
	private boolean toShelf(ServerLevel level, NpcWorld.Scan s, int minTicks, int maxTicks, boolean work) {
		if (s.shelves.isEmpty()) return false;
		BlockPos shelf = s.shelves.get(rnd.nextInt(s.shelves.size()));
		BlockPos front = NpcWorld.frontOf(level, shelf, rnd);
		if (front == null) return false;
		startMove(front, 0.6, Task.STAND, minTicks + rnd.nextInt(maxTicks - minTicks), shelf, work);
		return true;
	}

	private boolean sitAt(ServerLevel level, List<BlockPos> seats, int minTicks, int maxTicks, boolean work) {
		if (SeatApi.get() == null || seats.isEmpty()) return false;
		List<BlockPos> free = new ArrayList<>();
		for (BlockPos p : seats) {
			if (!badSeats.contains(p) && !SeatApi.get().isOccupied(level, p)) free.add(p);
		}
		if (free.isEmpty()) return false;
		return sitSpecific(level, free.get(rnd.nextInt(free.size())), minTicks, maxTicks, work);
	}

	private boolean sitSpecific(ServerLevel level, BlockPos seatPos, int minTicks, int maxTicks, boolean work) {
		BlockPos front = NpcWorld.exitNear(level, seatPos, rnd);
		if (front == null) { badSeats.add(seatPos); return false; }
		afterSeat = seatPos;
		startMove(front, 0.6, Task.SIT, minTicks + rnd.nextInt(Math.max(1, maxTicks - minTicks)), null, work);
		return task == Task.MOVE;
	}

	private void shopper(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		// 家具屋ならソファ・ベッドを試す
		if (x < 0.28F && sitAt(level, s.comfySeats, 500, 1500, false)) return;
		if (x < 0.36F && sitAt(level, s.anySeats, 500, 1800, false)) return;
		if (x < 0.8F && toShelf(level, s, 60, 160, false)) return;
		wander(level, 30, 120, 0.6);
	}

	private void clerk(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.55F && toShelf(level, s, 100, 220, true)) return; // 品出し
		if (!s.registers.isEmpty() && x < 0.9F) { // レジに戻る
			BlockPos reg = s.registers.get(rnd.nextInt(s.registers.size()));
			BlockPos front = NpcWorld.frontOf(level, reg, rnd);
			if (front != null) { startMove(front, 0.65, Task.STAND, 120 + rnd.nextInt(160), reg, false); return; }
		}
		wander(level, 20, 80, 0.6);
	}

	private void furnitureStaff(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.4F && toShelf(level, s, 80, 180, true)) return;
		if (x < 0.65F && !s.comfySeats.isEmpty()) { // 展示品の前で整える
			BlockPos f = s.comfySeats.get(rnd.nextInt(s.comfySeats.size()));
			BlockPos front = NpcWorld.frontOf(level, f, rnd);
			if (front != null) { startMove(front, 0.6, Task.STAND, 80 + rnd.nextInt(100), f, true); return; }
		}
		wander(level, 30, 120, 0.6);
	}

	private void patrol(ServerLevel level) {
		for (int i = 0; i < 6; i++) {
			BlockPos p = NpcWorld.randomStandable(level, npc.home(), npc.homeRadius(), rnd, 4);
			if (p != null && p.distSqr(npc.blockPosition()) > 25) {
				startMove(p, 0.65, Task.STAND, 30 + rnd.nextInt(70), null, false);
				return;
			}
		}
		idle(40);
	}

	private void office(ServerLevel level, NpcWorld.Scan s) {
		if (mySeat == null) mySeat = claimSeat(level, s);
		if (mySeat != null && !onBreak) {
			onBreak = true; // 次は休憩
			if (!badSeats.contains(mySeat) && sitSpecific(level, mySeat, 900, 3000, true)) return;
		}
		onBreak = false;
		if (!s.copiers.isEmpty() && rnd.nextFloat() < 0.4F) { // コピー機
			BlockPos c = s.copiers.get(rnd.nextInt(s.copiers.size()));
			BlockPos front = NpcWorld.frontOf(level, c, rnd);
			if (front != null) { startMove(front, 0.65, Task.STAND, 100 + rnd.nextInt(100), c, true); return; }
		}
		wander(level, 30, 100, 0.6);
	}

	private BlockPos claimSeat(ServerLevel level, NpcWorld.Scan s) {
		SeatApi api = SeatApi.get();
		List<NpcEntity> others = level.getEntitiesOfClass(NpcEntity.class, new AABB(npc.home()).inflate(npc.homeRadius() + 4), e -> e != npc);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (BlockPos p : s.officeChairs) {
			if (badSeats.contains(p)) continue;
			if (api != null && api.isOccupied(level, p)) continue;
			boolean claimed = false;
			for (NpcEntity o : others) {
				if (p.equals(o.brain().mySeat())) { claimed = true; break; }
			}
			if (claimed) continue;
			double d = p.distSqr(npc.blockPosition());
			if (d < bestD) { bestD = d; best = p; }
		}
		return best;
	}


	// ------------------------------------------------------------------ 第2弾の舞台の役

	/** list からランダムに1つ選んで、その前に立つ。無ければ false。 */
	private boolean visit(ServerLevel level, List<BlockPos> list, double speed, int minTicks, int maxTicks, boolean work) {
		if (list.isEmpty()) return false;
		BlockPos b = list.get(rnd.nextInt(list.size()));
		BlockPos front = NpcWorld.frontOf(level, b, rnd);
		if (front == null) return false;
		startMove(front, speed, Task.STAND, minTicks + rnd.nextInt(Math.max(1, maxTicks - minTicks)), b, work);
		return true;
	}

	/** コンビニ店員: レジ・ホットスナック付近で待機、たまに品出し。 */
	private void counterStaff(ServerLevel level, NpcWorld.Scan s, List<BlockPos> counters, float counterChance) {
		float x = rnd.nextFloat();
		if (x < counterChance && visit(level, counters, 0.65, 140, 300, false)) return;
		if (x < 0.85F && toShelf(level, s, 100, 220, true)) return;
		wander(level, 20, 80, 0.6);
	}

	/** 映画館スタッフ: ロビー（売店・チケット）とシアター入口（座席の通路）を行き来。 */
	private void theaterStaff(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.4F && visit(level, s.counters, 0.65, 140, 300, false)) return;
		if (x < 0.75F && visit(level, s.movieSeats, 0.65, 80, 200, true)) return;
		if (x < 0.9F && visit(level, s.doors, 0.65, 80, 200, false)) return;
		wander(level, 30, 100, 0.6);
	}

	/** ウェイター: call_button のあるテーブルを順に巡回、合間にカウンターへ戻る。 */
	private void waiter(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.65F && visit(level, s.callButtons, 0.7, 60, 140, true)) return;
		if (x < 0.85F && visit(level, s.counters, 0.65, 80, 200, false)) return;
		patrol(level);
	}

	/** 司書: カウンターで待機、本棚を整える。 */
	private void librarian(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.4F && visit(level, s.counters, 0.6, 160, 320, false)) return;
		if (x < 0.8F && (visit(level, s.books, 0.6, 100, 220, true) || toShelf(level, s, 100, 220, true))) return;
		wander(level, 40, 120, 0.55);
	}

	/** 生徒: 教室では自分の席（school_chair）に座る。体育館では走り回る。 */
	private void student(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (!s.gymProps.isEmpty()) { // 体育館: 跳び箱・マットの周りを走る
			if (x < 0.6F && visit(level, s.gymProps, 1.05, 30, 80, false)) return;
			wander(level, 10, 40, 1.05);
			return;
		}
		if (mySeat == null) mySeat = claimSchoolSeat(level, s);
		if (x < 0.75F && mySeat != null && !badSeats.contains(mySeat) && sitSpecific(level, mySeat, 900, 2800, false)) return;
		if (x < 0.85F && sitAt(level, NpcWorld.seatsFor(npc.role(), s), 600, 1800, false)) return;
		wander(level, 30, 100, 0.65);
	}

	private BlockPos claimSchoolSeat(ServerLevel level, NpcWorld.Scan s) {
		SeatApi api = SeatApi.get();
		List<NpcEntity> others = level.getEntitiesOfClass(NpcEntity.class, new AABB(npc.home()).inflate(npc.homeRadius() + 4), e -> e != npc);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (BlockPos p : s.schoolSeats) {
			if (badSeats.contains(p)) continue;
			if (api != null && api.isOccupied(level, p)) continue;
			boolean claimed = false;
			for (NpcEntity o : others) {
				if (p.equals(o.brain().mySeat())) { claimed = true; break; }
			}
			if (claimed) continue;
			double d = p.distSqr(npc.blockPosition());
			if (d < bestD) { bestD = d; best = p; }
		}
		return best;
	}

	/** 体育の先生: 体育館を巡回（跳び箱・マットの様子を見る）。 */
	private void peTeacher(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.5F && visit(level, s.gymProps, 0.7, 40, 120, false)) return;
		patrol(level);
	}

	/** 駅員: 改札付近に立つ、ホームを見回る。 */
	private void stationStaff(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.6F && visit(level, s.gates, 0.65, 120, 300, false)) return;
		patrol(level);
	}

	/** ゲーセン店員: 機械の列を巡回して点検する。 */
	private void arcadeStaff(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.7F && visit(level, s.machines, 0.65, 80, 200, true)) return;
		if (x < 0.85F && visit(level, s.counters, 0.65, 100, 220, false)) return;
		patrol(level);
	}

	/** 公園の人: ベンチに座る、噴水の周りを散歩。 */
	private void parkVisitor(ServerLevel level, NpcWorld.Scan s) {
		float x = rnd.nextFloat();
		if (x < 0.35F && sitAt(level, s.anySeats, 600, 2000, false)) return;
		if (x < 0.8F && !s.fountains.isEmpty()) { // 噴水の周り（半径3〜6）を一周するように歩く
			BlockPos f = s.fountains.get(rnd.nextInt(s.fountains.size()));
			for (int i = 0; i < 6; i++) {
				double ang = rnd.nextDouble() * Math.PI * 2;
				double dist = 3 + rnd.nextDouble() * 3;
				BlockPos p = NpcWorld.findStandable(level, f.offset((int) Math.round(Math.cos(ang) * dist), 0, (int) Math.round(Math.sin(ang) * dist)), 2, 3);
				if (p != null) { startMove(p, 0.55, Task.STAND, 20 + rnd.nextInt(80), f, false); return; }
			}
		}
		wander(level, 30, 120, 0.55);
	}

	private void teacher(ServerLevel level, NpcWorld.Scan s) {
		if (rnd.nextFloat() < 0.7F && sitAt(level, NpcWorld.seatsFor(npc.role(), s), 600, 2400, false)) return;
		wander(level, 40, 160, 0.65); // たまに立って歩く
	}

	// ------------------------------------------------------------------ 追跡（店員・警備員）

	private NpcSettings.Security secMode() {
		return npc.level() instanceof ServerLevel sl ? NpcSettings.security(sl.getServer()) : NpcSettings.Security.NORMAL;
	}

	/** 追ってよい相手か（隠れ・変装中でない、警備員なら買収されていない・設定が off でない）。 */
	boolean pursuable(Player p) {
		if (!ReactionRules.canPursue(npc.role(), p.getUUID())) return false;
		if (ReactionRules.isChaser(npc.role()) && npc.level() instanceof ServerLevel gl && NpcGoodDeeds.isActive(gl, p.getUUID())) return false; // 良いことをした直後30秒は追わない
		if (npc.role() == NpcRole.SECURITY) {
			if (secMode() == NpcSettings.Security.OFF) return false;
			if (npc.level() instanceof ServerLevel sl && NpcBribes.isBribed(sl, p.getUUID())) return false;
		}
		return true;
	}

	/** 買収された: 追っていたら諦める。 */
	void onBribed(Player p) {
		if ((task == Task.CHASE || task == Task.SCOLD_GO || task == Task.SCOLD) && p.getUUID().equals(target)) {
			npc.getNavigation().stop();
			target = null;
			idle(100);
		}
	}

	void startChase(Player p) {
		if (!pursuable(p)) return; // 隠れている・店員に変装中は追わない
		interruptAll();
		long now = npc.level().getGameTime();
		boolean fresh = now - lastChaseTick > 200; // 追い直しでは NPC_CHASE を連発しない
		lastChaseTick = now;
		target = p.getUUID();
		task = Task.CHASE;
		timer = secMode() == NpcSettings.Security.WEAK ? 200 : 400; // 最大20秒（weak は10秒）
		lostSight = 0;
		closeTicks = 0;
		npc.sayText('A', NpcLines.pick(npc.role(), Reaction.CHASE, rnd), 60);
		npc.voice(NpcSounds.ANGRY, SoundEvents.VILLAGER_NO, 1.0F);
		if (fresh) npc.fire(Reaction.CHASE, p);
		npc.getNavigation().moveTo(p, chaseSpeed());
	}

	/** 26.2 の実速度は MOVEMENT_SPEED(0.5) x 倍率 の2乗に比例。歩き 0.7 ≒ 3b/s から、警備員 0.9 ≒ 5b/s（全力ダッシュ 5.6b/s より少し遅い）、店員 0.85 ≒ 4.4b/s。 */
	private double chaseSpeed() { return npc.role() == NpcRole.SECURITY ? 0.9 : 0.85; }

	private void tickChase(ServerLevel level) {
		Player p = target == null ? null : level.getPlayerByUUID(target);
		if (p == null || !p.isAlive() || p.isSpectator()) { idle(60); return; }
		if (!pursuable(p)) { // 追跡中に隠れた・変装した → 見失う
			npc.getNavigation().stop();
			npc.sayText('N', NpcLines.LOST_TARGET, 60);
			idle(80);
			return;
		}
		npc.getLookControl().setLookAt(p);
		if (npc.tickCount % 6 == 0) npc.getNavigation().moveTo(p, chaseSpeed());
		double d = npc.distanceTo(p);
		lostSight = npc.hasLineOfSight(p) ? 0 : lostSight + 1;
		if (--timer <= 0 || lostSight > 100 || d > 48) {
			npc.getNavigation().stop();
			npc.sayText('N', lostSight > 100 || d > 48 ? NpcLines.LOST_TARGET : NpcLines.CHASE_GIVEUP, 60);
			idle(80);
			return;
		}
		if (d < 2.2) {
			if (npc.role() == NpcRole.SECURITY) {
				escort(level, p);
			} else if (++closeTicks == 1) {
				npc.swing(InteractionHand.MAIN_HAND);
				npc.sayText('A', NpcLines.pick(npc.role(), Reaction.ANGRY, rnd), 55);
			} else if (closeTicks > 30) {
				npc.getNavigation().stop();
				npc.sayText('N', NpcLines.CALM_DOWN, 40);
				idle(100);
			}
		} else {
			closeTicks = 0;
		}
	}

	/** 警備員が追いついた: 確保 → マップの出口へつまみ出し → そのマップは30秒出禁。 */
	private void escort(ServerLevel level, Player p) {
		npc.getNavigation().stop();
		npc.sayText('A', NpcLines.CAUGHT, 60);
		npc.swing(InteractionHand.MAIN_HAND);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 1.0F, 0.8F);
		String key = NpcBans.areaKey(level, npc.blockPosition());
		Vec3 exit = exitFor(level, p);
		NpcBans.ban(level, p.getUUID(), key);
		if (p.isPassenger()) p.stopRiding(); // カートなどに乗っていたら降ろす
		p.teleportTo(level, exit.x, exit.y, exit.z, Set.of(), p.getYRot(), p.getXRot(), true);
		if (p instanceof ServerPlayer sp) {
			sp.sendSystemMessage(Component.literal("警備員につまみ出された！ このエリアは30秒間出禁です"), true);
		}
		npc.fireType(PrankType.SECURITY_CAUGHT, p, npc);
		NpcReactions.broadcast(level, npc.position(), 14.0, Reaction.LAUGH, p, npc, 4);
		task = Task.STAND;
		timer = 70;
		focus = null;
		lookEntity = null;
		working = false;
		target = null;
	}

	/** つまみ出し先: MapApi.exitPoint、無ければ警備員から見て反対側へ20ブロック離れた立てる場所。 */
	private Vec3 exitFor(ServerLevel level, Player p) {
		MapApi api = MapApi.get();
		if (api != null) {
			Optional<Vec3> e = api.exitPoint(level, p.blockPosition());
			if (e.isEmpty()) e = api.exitPoint(level, npc.blockPosition());
			if (e.isPresent()) return e.get();
		}
		Vec3 dir = p.position().subtract(npc.position());
		dir = new Vec3(dir.x, 0, dir.z);
		if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(1, 0, 0);
		dir = dir.normalize();
		double[] angles = {0, 0.6, -0.6, 1.2, -1.2, 2.0, -2.0, Math.PI};
		for (double a : angles) {
			double cos = Math.cos(a), sin = Math.sin(a);
			double dx = dir.x * cos - dir.z * sin;
			double dz = dir.x * sin + dir.z * cos;
			BlockPos probe = BlockPos.containing(p.getX() + dx * 20, p.getY(), p.getZ() + dz * 20);
			if (!level.isLoaded(probe)) continue;
			BlockPos ok = NpcWorld.findStandable(level, probe, 5, 8);
			if (ok != null) return Vec3.atBottomCenterOf(ok);
		}
		return new Vec3(p.getX() + dir.x * 20, p.getY(), p.getZ() + dir.z * 20);
	}

	/** 出禁中のプレイヤーを見つけたら追う（警備員）。 */
	private void checkBans(ServerLevel level) {
		if (secMode() == NpcSettings.Security.OFF) return;
		String myKey = null;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			double d2 = npc.distanceToSqr(p);
			if (d2 > 24 * 24) continue;
			String key = NpcBans.areaKey(level, p.blockPosition());
			if (!NpcBans.isBanned(level, p.getUUID(), key)) continue;
			if (!pursuable(p)) continue; // 隠れている間は発見しない
			if (d2 > 10 * 10 && !npc.hasLineOfSight(p)) continue;
			if (myKey == null) myKey = NpcBans.areaKey(level, npc.blockPosition());
			if (!myKey.equals(key)) continue; // 同じマップの警備員だけ
			startChase(p);
			npc.sayText('A', NpcLines.BANNED_NOTE, 55);
			return;
		}
	}

	// ------------------------------------------------------------------ 説教（先生・教頭）

	void startScold(Player p) {
		if (!pursuable(p)) return;
		interruptAll();
		target = p.getUUID();
		task = Task.SCOLD_GO;
		timer = 240;
		scoldLines = NpcLines.pickSeveral(npc.role(), Reaction.SCOLD, 3, rnd);
		npc.sayText('A', NpcLines.pick(npc.role(), Reaction.ANGRY, rnd), 50);
		npc.voice(NpcSounds.ANGRY, SoundEvents.VILLAGER_NO, 1.0F);
		npc.getNavigation().moveTo(p, 0.95);
	}

	private void tickScold(ServerLevel level) {
		Player p = target == null ? null : level.getPlayerByUUID(target);
		if (p == null || !p.isAlive() || p.isSpectator()) { idle(60); return; }
		if (!pursuable(p)) { // 説教中に隠れたら見失う
			npc.getNavigation().stop();
			npc.sayText('N', NpcLines.LOST_TARGET, 60);
			idle(80);
			return;
		}
		npc.getLookControl().setLookAt(p);
		double d = npc.distanceTo(p);
		if (task == Task.SCOLD_GO) {
			if (npc.tickCount % 6 == 0) npc.getNavigation().moveTo(p, 0.95);
			if (d < 2.8) {
				beginScold(p);
			} else if (--timer <= 0) {
				npc.getNavigation().stop();
				idle(60);
			}
			return;
		}
		// SCOLD: セリフ3連発（約2.5秒間隔）
		timer++;
		if (d > 3.6 && npc.tickCount % 6 == 0) npc.getNavigation().moveTo(p, 1.0);
		else if (d <= 3.6) npc.getNavigation().stop();
		if (timer == 50 || timer == 100) {
			int i = timer / 50;
			if (i < scoldLines.size()) {
				npc.sayText('A', scoldLines.get(i), 50);
				npc.swing(InteractionHand.MAIN_HAND);
				npc.voice(NpcSounds.ANGRY, null, 0.8F);
			}
		}
		if (timer >= 155) {
			npc.sayText('N', NpcLines.CALM_DOWN, 40);
			idle(100);
			target = null;
		}
	}

	private void beginScold(Player p) {
		task = Task.SCOLD;
		timer = 0;
		npc.getNavigation().stop();
		p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 3)); // 鈍足4秒
		npc.sayText('A', scoldLines.isEmpty() ? "こら！" : scoldLines.get(0), 50);
		npc.swing(InteractionHand.MAIN_HAND);
		npc.voice(NpcSounds.ANGRY, SoundEvents.VILLAGER_NO, 1.0F);
		npc.fire(Reaction.SCOLD, p);
	}

	// ------------------------------------------------------------------ 逃走・転倒

	void startFlee(Entity from) {
		interruptAll();
		Vec3 away = null;
		Vec3 fromPos = from != null ? from.position() : npc.position().add(rnd.nextDouble() - 0.5, 0, rnd.nextDouble() - 0.5);
		away = LandRandomPos.getPosAway(npc, 14, 7, fromPos);
		if (away == null) {
			BlockPos p = NpcWorld.randomStandable(npc.level(), npc.home(), npc.homeRadius(), rnd, 6);
			if (p != null) away = Vec3.atBottomCenterOf(p);
		}
		task = Task.FLEE;
		timer = 140;
		if (away != null) npc.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
	}

	private void tickFlee() {
		if (--timer <= 0 || npc.getNavigation().isDone()) {
			npc.getNavigation().stop();
			idle(50 + rnd.nextInt(40));
		}
	}


	// ------------------------------------------------------------------ 車道・転倒からの復帰

	/** 近くの車道の外（歩道側）の立てる場所へ移る。見つからなければ false。 */
	private boolean leaveLane(ServerLevel level, int maxDist) {
		BlockPos me = npc.blockPosition();
		for (int dist = 4; dist <= maxDist + 4; dist += 2) {
			int off = rnd.nextInt(12);
			for (int k = 0; k < 12; k++) {
				double ang = (k + off) * Math.PI / 6.0;
				BlockPos p = NpcWorld.findStandable(level, me.offset((int) Math.round(Math.cos(ang) * dist), 0, (int) Math.round(Math.sin(ang) * dist)), 2, 3);
				if (p == null || NpcWorld.onLane(level, p)) continue;
				if (!npc.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0)) continue;
				task = Task.MOVE;
				dest = Vec3.atBottomCenterOf(p);
				moveLimit = 20 * 20;
				stuckChecks = 0;
				lastCheckPos = npc.position();
				afterTask = Task.STAND;
				afterTicks = 40;
				focus = null;
				return true;
			}
		}
		return false;
	}

	/** 車が前で待っている: 道路の外へ避ける（追跡・説教・転倒中は除く）。 */
	void stepOffRoad(CarEntity car) {
		if (task == Task.CHASE || task == Task.SCOLD_GO || task == Task.SCOLD || task == Task.DOWN) return;
		if (!(npc.level() instanceof ServerLevel level)) return;
		if (task == Task.SIT) standUp(level);
		npc.sayText('N', "あ、すみません", 40);
		leaveLane(level, 8);
	}

	/** 倒れたまま10秒続いた: 起き上がらせる。 */
	void recoverFromFall() {
		npc.setFlag(NpcEntity.F_FALLEN, false);
		npc.getNavigation().stop();
		idle(25);
	}

	// ------------------------------------------------------------------ 道案内（お願い）

	private Vec3 guideDest;

	boolean isGuiding() { return task == Task.GUIDE; }

	/** プレイヤーの前を歩いて目的地へ案内する。離れたら待つ。 */
	void startGuide(Player p, Vec3 dest) {
		interruptAll();
		target = p.getUUID();
		guideDest = dest;
		task = Task.GUIDE;
	}

	private void tickGuide(ServerLevel level) {
		Player p = target == null ? null : level.getPlayerByUUID(target);
		if (p == null || !p.isAlive() || guideDest == null) { idle(40); return; }
		double d = npc.distanceTo(p);
		if (npc.tickCount % 10 == 0) {
			if (d > 7.0) npc.getNavigation().moveTo(p, 0.9);            // 置いていかれそうなら戻る
			else npc.getNavigation().moveTo(guideDest.x, guideDest.y, guideDest.z, 0.75); // 目的地へ先導
		}
		if (d > 7.0 || npc.distanceToSqr(guideDest) < 9.0) npc.getLookControl().setLookAt(p);
	}

	void startFall() {
		interruptAll();
		task = Task.DOWN;
		timer = 100; // 横倒し約5秒（助け起こす時間。10秒以上続けば NpcEntity の見張りが起こす）
		npc.setFlag(NpcEntity.F_FALLEN, true);
		npc.setDeltaMovement(npc.getDeltaMovement().add(0, 0.25, 0));
	}

	private void tickDown() {
		if (--timer <= 0) {
			npc.setFlag(NpcEntity.F_FALLEN, false); // 起き上がる（描画側が約0.3秒で起こす）
			idle(25);
		}
	}
}
