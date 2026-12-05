package dev.meiwaku.venue.entity;

import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueBlocks;
import dev.meiwaku.venue.VenueEntities;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.block.TrainRailMarkerBlock;
import dev.meiwaku.venue.logic.TrainPath;
import dev.meiwaku.venue.logic.TrainSchedule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 電車（3両編成・箱型・オレンジ帯）。時刻の純関数 {@link TrainSchedule} で位置を決める（サーバーもクライアントも同じ計算）。
 * 当たり判定は床の薄い板だけ（車内の床の上に立てる）。床の上の実体は電車と一緒に動かす。保存されない（index 0 のマーカーが出し直す）。
 */
public class TrainEntity extends Entity {
	private static final EntityDataAccessor<String> PATH = SynchedEntityData.defineId(TrainEntity.class, EntityDataSerializers.STRING);

	public static final double CAR_LENGTH = 18.0;   // 3両 × 6ブロック（モデル6区画 × 3）
	public static final double SLAB_WIDTH = 4.6;
	public static final double SLAB_THICK = 0.3;
	public static final double BODY_HEIGHT = 3.0;
	public static final double EXT = 36.0;
	public static final double CRUISE = 0.9;
	public static final double ACCEL = 0.02;

	/** 走路が塞がって消えた電車の再出現を止める（マーカー0の key → この game time まで出さない）。60秒ごとに塞がりを確認して再開。 */
	private static final java.util.Map<Long, Long> BLOCKED = new java.util.HashMap<>();
	public static final int BLOCKED_RECHECK = 1200;

	public static boolean isHeld(ServerLevel level, BlockPos marker0) {
		Long until = BLOCKED.get(dev.meiwaku.venue.block.VenueBlock.key(level, marker0));
		return until != null && level.getGameTime() < until;
	}

	public static void clearHeld() { BLOCKED.clear(); }

	private void hold(ServerLevel level) {
		if (this.anchor != null) BLOCKED.put(dev.meiwaku.venue.block.VenueBlock.key(level, this.anchor), level.getGameTime() + BLOCKED_RECHECK);
	}

	private String pathStr = "";
	private TrainPath path;
	private TrainSchedule schedule;
	private BlockPos anchor;
	private boolean alongX = true;
	private boolean trainVisible;
	private double door;
	private TrainSchedule.State state;
	private Vec3 lastPos;
	private int scanRetry;
	private boolean nearSound;
	private List<BlockPos> markers = List.of();
	private double clearMin = -1.0E9, clearMax = 1.0E9;   // 走れる区間（道のり s）。固いブロックで途切れたらそこまで

	public TrainEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** index 0 のマーカーから出す。 */
	public static TrainEntity spawnAt(ServerLevel level, BlockPos marker) {
		TrainEntity t = VenueEntities.TRAIN.create(level, EntitySpawnReason.COMMAND);
		if (t == null) return null;
		t.anchor = marker.immutable();
		t.setPos(marker.getX() + 0.5, marker.getY(), marker.getZ() + 0.5);
		level.addFreshEntity(t);
		return t;
	}

	// ---------------------------------------------------------------- 基本設定
	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(PATH, ""); }

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}

	@Override
	public boolean isPickable() { return false; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public boolean isAlwaysTicking() { return true; }

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }

	/** 乗れる（床の上に立てる）。見えている間だけ。 */
	@Override
	public boolean canBeCollidedWith(Entity other) { return this.trainVisible && !(other instanceof TrainEntity); }

	/** 当たり判定は床の板。走路が x 沿いか z 沿いかで向きを変える。見えていない間はごく小さく。 */
	@Override
	protected AABB makeBoundingBox(Vec3 p) {
		if (!this.trainVisible) return new AABB(p.x - 0.1, p.y - 0.1, p.z - 0.1, p.x + 0.1, p.y, p.z + 0.1);
		double hx = this.alongX ? CAR_LENGTH / 2.0 : SLAB_WIDTH / 2.0;
		double hz = this.alongX ? SLAB_WIDTH / 2.0 : CAR_LENGTH / 2.0;
		return new AABB(p.x - hx, p.y - SLAB_THICK, p.z - hz, p.x + hx, p.y, p.z + hz);
	}

	// ---------------------------------------------------------------- 状態（描画用）
	public boolean isTrainVisible() { return this.trainVisible; }
	public double doorOpen() { return this.door; }
	public boolean isAlongX() { return this.alongX; }

	/** 床に乗っている（車内にいる）か。 */
	public boolean carries(Entity e) {
		if (!this.trainVisible || e == this) return false;
		AABB zone = this.getBoundingBox().inflate(0.0, 0.0, 0.0).expandTowards(0.0, BODY_HEIGHT + 0.5, 0.0);
		return zone.intersects(e.getBoundingBox()) && e.getY() < this.getY() + 1.8;
	}

	// ---------------------------------------------------------------- tick
	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		if (!level.isClientSide() && level instanceof ServerLevel sl) this.serverSetup(sl);
		String ps = this.entityData.get(PATH);
		if (!ps.equals(this.pathStr)) {
			this.pathStr = ps;
			this.path = TrainPath.decode(ps);
			this.schedule = this.path == null ? null : new TrainSchedule(this.path.length(), this.path.stopS(), EXT, CRUISE, ACCEL);
			this.alongX = this.path == null || this.path.axis() == 0;
		}
		if (this.schedule == null) return;
		if (!level.isClientSide() && this.tickCount % 100 == 50 && !this.markersIntact((ServerLevel) level)) { this.discard(); return; }
		TrainSchedule.State s = this.schedule.at(level.getGameTime());
		if (!level.isClientSide() && (s.s() < this.clearMin || s.s() > this.clearMax)) {
			// 走路の途中に固いブロックがある: その手前で止まって消える（riders は駅へ戻す）
			if (this.trainVisible) this.dropRiders(this.findRiders());
			if (level instanceof ServerLevel hs) this.hold(hs);
			this.discard();
			return;
		}
		TrainSchedule.State prev = this.state;
		this.state = s;
		this.door = s.door();
		boolean wasVisible = this.trainVisible;
		double[] a = this.path.at(s.s());
		Vec3 np = new Vec3(a[0], a[1], a[2]);
		Vec3 old = this.position();
		List<Entity> riders = wasVisible && !this.isRemoved() ? this.findRiders() : List.of();
		this.trainVisible = s.visible();
		this.setPos(np);
		if (wasVisible && this.trainVisible) {
			Vec3 delta = np.subtract(old);
			if (delta.lengthSqr() > 1.0E-8 && delta.lengthSqr() < 4.0) {
				for (Entity r : riders) r.move(MoverType.SHULKER_BOX, delta);
			}
		} else if (wasVisible && !this.trainVisible && !level.isClientSide()) {
			this.dropRiders(riders);
		}
		if (!level.isClientSide() && level instanceof ServerLevel sl) this.serverEffects(sl, prev, s);
	}

	/** 走路のマーカーがまだ置かれているか（読み込み済みの範囲だけ見る）。 */
	private boolean markersIntact(ServerLevel level) {
		for (BlockPos p : this.markers) {
			if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) continue;
			if (!level.getBlockState(p).is(VenueBlocks.TRAIN_RAIL_MARKER)) return false;
		}
		return true;
	}

	/** 走路（両端の助走路を含む）に沿って、車体の通る空間（幅3×高さ3）に固いブロックがないか調べ、停止点から連続して走れる区間を求める。 */
	private void computeClearRange(ServerLevel level, TrainPath tp) {
		double stop = tp.stopS();
		this.clearMin = -EXT; this.clearMax = tp.length() + EXT;
		if (this.isBlocked(level, tp, stop)) { this.clearMin = 1; this.clearMax = 0; return; }
		for (double s = stop; s <= tp.length() + EXT; s += 0.5) {
			if (this.isBlocked(level, tp, s)) { this.clearMax = Math.max(stop, s - 0.5 - CAR_LENGTH / 2.0); break; }
		}
		for (double s = stop; s >= -EXT; s -= 0.5) {
			if (this.isBlocked(level, tp, s)) { this.clearMin = Math.min(stop, s + 0.5 + CAR_LENGTH / 2.0); break; }
		}
	}

	private boolean isBlocked(ServerLevel level, TrainPath tp, double s) {
		double[] a = tp.at(s);
		boolean x = tp.axis() == 0;
		for (int lat = -1; lat <= 1; lat++) {
			for (int dy = 0; dy < 3; dy++) {
				BlockPos p = BlockPos.containing(a[0] + (x ? 0 : lat), a[1] + dy + 0.01, a[2] + (x ? lat : 0));
				if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) continue;   // 読み込まれていない所は塞がっていないとみなす
				BlockState bs = level.getBlockState(p);
				if (!bs.getCollisionShape(level, p).isEmpty()) return true;
			}
		}
		return false;
	}

	private List<Entity> findRiders() {
		AABB zone = this.getBoundingBox().expandTowards(0.0, BODY_HEIGHT + 0.5, 0.0);
		List<Entity> out = new ArrayList<>();
		for (Entity e : this.level().getEntities(this, zone, x -> !(x instanceof TrainEntity) && x.isAlive() && !x.isPassenger())) {
			if (e.getY() < this.getY() + 1.8) out.add(e);
		}
		return out;
	}

	/** 走り去って見えなくなったとき、乗ったままの実体は駅に戻す。 */
	private void dropRiders(List<Entity> riders) {
		double[] a = this.path.at(this.path.stopS());
		for (Entity r : riders) {
			if (r instanceof ServerPlayer sp) sp.connection.teleport(a[0], a[1] + 0.1, a[2], sp.getYRot(), sp.getXRot());
			else r.teleportTo(a[0], a[1] + 0.1, a[2]);
		}
	}

	// ---------------------------------------------------------------- サーバー側
	/** 走路（マーカー）を集めて同期する。マーカーが見つからないうちは数秒おきに再挑戦。 */
	private void serverSetup(ServerLevel level) {
		if (!this.entityData.get(PATH).isEmpty()) return;
		if (this.tickCount % 40 != 1) return;
		if (++this.scanRetry > 4) { this.hold(level); this.discard(); return; }   // 走路のマーカーが見つからなければ自分で消える
		BlockPos a = this.anchor != null ? this.anchor : this.blockPosition();
		List<BlockPos> best = new ArrayList<>();
		for (int axis = 0; axis < 2; axis++) {
			List<BlockPos> found = new ArrayList<>();
			for (int d = -110; d <= 110; d++) {
				BlockPos p = axis == 0 ? a.offset(d, 0, 0) : a.offset(0, 0, d);
				if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) continue;
				if (level.getBlockState(p).is(VenueBlocks.TRAIN_RAIL_MARKER)) found.add(p);
			}
			if (found.size() > best.size()) best = found;
		}
		if (best.size() < 2) return;
		best.sort(Comparator.comparingInt(p -> level.getBlockState(p).getValue(TrainRailMarkerBlock.INDEX)));
		List<double[]> pts = new ArrayList<>();
		List<Integer> ids = new ArrayList<>();
		int lastIdx = -1;
		for (BlockPos p : best) {
			BlockState bs = level.getBlockState(p);
			int idx = bs.getValue(TrainRailMarkerBlock.INDEX);
			if (idx == lastIdx) continue;
			lastIdx = idx;
			pts.add(new double[] {p.getX() + 0.5, p.getY(), p.getZ() + 0.5});
			ids.add(idx);
		}
		if (pts.size() < 2) return;
		TrainPath tp = new TrainPath(pts, ids);
		this.markers = new ArrayList<>(best);
		this.computeClearRange(level, tp);
		if (this.clearMin >= this.clearMax) { this.hold(level); this.discard(); return; }   // 停止点が固いブロックで塞がれている
		this.entityData.set(PATH, tp.encode());
	}

	private void serverEffects(ServerLevel level, TrainSchedule.State prev, TrainSchedule.State s) {
		if (prev == null || this.path == null) return;
		double[] stop = this.path.at(this.path.stopS());
		Vec3 stopPos = new Vec3(stop[0], stop[1] + 1.0, stop[2]);
		if (s.dwellTick() >= 0) {
			int d = s.dwellTick(), pd = prev.dwellTick();
			if (pd < 0 || d < pd) Fx.sound(level, stopPos, VenueSounds.TRAIN_DOOR, 2.5F, 1.0F);
			if (crossed(pd, d, TrainSchedule.MELODY_AT)) Fx.sound(level, stopPos, VenueSounds.TRAIN_MELODY, 3.0F, 1.0F);
			if (crossed(pd, d, TrainSchedule.CLOSE_WARN_AT)) Fx.sound(level, stopPos, VenueSounds.TRAIN_DOOR, 2.5F, 0.8F);
			this.nearSound = false;
		} else if (s.phase() == TrainSchedule.Phase.APPROACH) {
			boolean near = Math.abs(s.s() - this.path.stopS()) < 50.0;
			if (near && !this.nearSound) Fx.sound(level, stopPos, VenueSounds.TRAIN_RUMBLE, 3.0F, 1.0F);
			this.nearSound = near;
		}
	}

	private static boolean crossed(int prev, int now, int at) { return prev < at && now >= at; }
}
