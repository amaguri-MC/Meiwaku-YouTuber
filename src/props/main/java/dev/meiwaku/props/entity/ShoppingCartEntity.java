package dev.meiwaku.props.entity;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModItems;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.block.ProductShelfBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * ショッピングカート。サーバーが物理を計算する（クライアントは位置を受け取って描画するだけ）。
 * 右クリックで乗る（WASD で運転・ダッシュで加速）／乗らずに殴ると押せる／低速で mob にぶつかると乗せられる。
 */
public class ShoppingCartEntity extends Entity {
	private static final double GRAVITY = 0.08;
	private static final double ACCEL = 0.028;
	private static final double ACCEL_DASH = 0.05;
	private static final double ACCEL_BACK = 0.014;
	private static final double FRICTION_DRIVEN = 0.94;
	private static final double FRICTION_FREE = 0.965;
	private static final double MAX_SPEED = 1.6;
	private static final double CRASH_SPEED = 0.32;
	private static final int RIDE_EVENT_INTERVAL = 100;
	private static final int MOB_RIDE_LIMIT = 240;

	private double lastY = Double.NaN;
	private int lastRideEvent = -RIDE_EVENT_INTERVAL;
	private int lastCrashTick = -100;
	private final Map<UUID, Integer> hitCooldown = new HashMap<>();
	private final Map<UUID, Integer> boarded = new HashMap<>();

	public ShoppingCartEntity(EntityType<?> type, Level level) {
		super(type, level);
	}

	// ---------------------------------------------------------------- 基本設定
	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}

	@Override
	protected double getDefaultGravity() { return GRAVITY; }

	@Override
	public boolean isPickable() { return true; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public float maxUpStep() { return 0.6F; } // 半ブロックの段差（階段・ハーフ）は越える。フルブロックの棚は越えない

	@Override
	protected boolean canAddPassenger(Entity passenger) { return this.getPassengers().size() < 2; }

	@Override
	public ItemStack getPickResult() { return new ItemStack(ModItems.SHOPPING_CART); }

	/**
	 * 乗り手の「足元」の位置（カート中心からの local。カートの向き yRot で回る）。
	 * プレイヤーは座りポーズを避けられない（apidump に shouldRiderSit 相当の宣言が無い）ので、かごの中に座る:
	 * 足元の高さ 0.45 = かごの底の上面。プレイヤーは後ろ寄り、mob は前寄り（プレイヤーがいなければ中央）。
	 */
	private Vec3 seatLocal(Entity passenger) {
		if (passenger instanceof Player) return new Vec3(0.0, 0.45, -0.2);
		boolean hasPlayer = this.getPassengers().stream().anyMatch(e -> e instanceof Player);
		return new Vec3(0.0, 0.45, hasPlayer ? 0.35 : 0.1);
	}

	private Vec3 seatWorld(Entity passenger) {
		return this.position().add(this.seatLocal(passenger).yRot((float) Math.toRadians(-this.getYRot())));
	}

	/**
	 * Entity#positionRider(Entity)（final）は、この protected 版を MoveFunction（既定は setPos = 足元の座標）つきで呼ぶ。
	 * Boat・Minecart・Horse もこちらを override している。取り付け点の差し引きに頼らず、足元の座標を直接渡す。
	 */
	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction move) {
		if (!this.hasPassenger(passenger)) return;
		Vec3 p = this.seatWorld(passenger);
		move.accept(passenger, p.x, p.y, p.z);
	}

	/** 他の処理（降り位置など）が参照する場合のため、positionRider と同じ足元になる値を返す（足元 + 取り付け点）。 */
	@Override
	public Vec3 getPassengerRidingPosition(Entity passenger) {
		return this.seatWorld(passenger).add(passenger.getVehicleAttachmentPoint(this));
	}

	// ---------------------------------------------------------------- クライアントの補間（Boat・Minecart と同じ InterpolationHandler）
	private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);

	@Override
	public InterpolationHandler getInterpolation() { return this.interpolation; }

	// ---------------------------------------------------------------- 当たり判定（長さ 1.6 × 幅 0.9 を向きに合わせた外接 AABB）
	private static final double BOX_LEN = 1.6, BOX_WID = 0.9, BOX_H = 1.0;

	@Override
	protected AABB makeBoundingBox(Vec3 pos) {
		double r = Math.toRadians(this.getYRot());
		double s = Math.abs(Math.sin(r)), c = Math.abs(Math.cos(r));
		double hx = (s * BOX_LEN + c * BOX_WID) * 0.5, hz = (c * BOX_LEN + s * BOX_WID) * 0.5;
		return new AABB(pos.x - hx, pos.y, pos.z - hz, pos.x + hx, pos.y + BOX_H, pos.z + hz);
	}

	/** 向きが変わったら箱を作り直す。壁にめり込む形になるときは変えない（挟まって動けなくなるのを防ぐ）。 */
	private void refreshBox() {
		AABB nb = this.makeBoundingBox(this.position());
		if (!nb.equals(this.getBoundingBox()) && this.level().noCollision(this, nb)) this.setBoundingBox(nb);
	}

	// ---------------------------------------------------------------- 操作
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (player.isSecondaryUseActive()) {
			this.ejectPassengers();
			if (!player.getAbilities().instabuild) {
				ItemStack st = new ItemStack(ModItems.SHOPPING_CART);
				if (!player.getInventory().add(st)) player.drop(st, false);
			}
			this.discard();
			return InteractionResult.SUCCESS_SERVER;
		}
		// リード（lead）を持って右クリック → 連れている mob をカゴに乗せる
		if (player.getMainHandItem().is(Items.LEAD) && this.level() instanceof ServerLevel sl) {
			AABB near = player.getBoundingBox().inflate(10.0);
			for (Mob m : sl.getEntitiesOfClass(Mob.class, near, mm -> mm.getLeashHolder() == player && !mm.isPassenger())) {
				if (this.getPassengers().size() >= 2) break;
				m.removeLeash();
				if (m.startRiding(this)) {
					this.boarded.put(m.getUUID(), this.tickCount);
					return InteractionResult.SUCCESS_SERVER;
				}
			}
		}
		if (player.isPassenger()) return InteractionResult.PASS;
		if (player.startRiding(this)) {
			this.setYRot(player.getYRot());
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}

	/** 殴ると押せる。壊れない。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (attacker instanceof Player p && !this.hasPassenger(p)) {
			Vec3 look = p.getLookAngle();
			Vec3 dir = new Vec3(look.x, 0.0, look.z);
			if (dir.lengthSqr() > 1.0E-4) {
				dir = dir.normalize();
				this.setYRot((float) (Math.atan2(-dir.x, dir.z) * 57.29577951308232));
				Vec3 v = this.getDeltaMovement();
				this.setDeltaMovement(v.x + dir.x * 0.55, Math.min(v.y, 0.0), v.z + dir.z * 0.55);
				Fx.sound(level, this.position(), ModSounds.CART_ROLL, 0.8F, 1.1F);
			}
			return true;
		}
		return false;
	}

	/** 消火器などによる加速（運転中に使う）。 */
	public void boost(Vec3 dir, double amount) {
		Vec3 v = this.getDeltaMovement();
		Vec3 h = new Vec3(v.x, 0.0, v.z).add(dir.normalize().scale(amount));
		if (h.length() > MAX_SPEED) h = h.normalize().scale(MAX_SPEED);
		this.setDeltaMovement(h.x, v.y, h.z);
	}

	public Vec3 heading() {
		double r = Math.toRadians(this.getYRot());
		return new Vec3(-Math.sin(r), 0.0, Math.cos(r));
	}

	// ---------------------------------------------------------------- 車輪の見た目（クライアントのみ。物理には使わない）
	/** 車輪の転がり角（度）と前輪の首振り角（度）。前の値は補間用。 */
	public float wheelRoll, wheelRollO, swivel, swivelO;
	private double wLastX, wLastZ;
	private boolean wInit;

	private void tickWheels() {
		this.wheelRollO = this.wheelRoll;
		this.swivelO = this.swivel;
		double dx = this.getX() - this.wLastX, dz = this.getZ() - this.wLastZ;
		boolean had = this.wInit;
		this.wLastX = this.getX();
		this.wLastZ = this.getZ();
		this.wInit = true;
		if (!had) return;
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist > 0.01) {
			float travel = (float) Math.toDegrees(Math.atan2(-dx, dz)); // heading() と同じ向きの定義
			float rel = Mth.wrapDegrees(travel - this.getYRot());
			float sign = 1.0F;
			if (Math.abs(rel) > 90.0F) { rel = Mth.wrapDegrees(rel + 180.0F); sign = -1.0F; } // 後退
			rel = Mth.clamp(rel, -70.0F, 70.0F);
			this.swivel += Mth.wrapDegrees(rel - this.swivel) * 0.35F;
			this.wheelRoll += sign * (float) Math.toDegrees(dist / 0.09); // 車輪の半径 約0.09 ブロック
		} else {
			this.swivel += Mth.wrapDegrees(0.0F - this.swivel) * 0.05F; // 止まっているときはゆっくり戻る
		}
		this.wheelRoll = this.wheelRoll % 360.0F;
		this.wheelRollO = Mth.wrapDegrees(this.wheelRollO - this.wheelRoll) + this.wheelRoll; // 周回の境目で補間が逆回りしない
	}

	// ---------------------------------------------------------------- 毎tick
	@Override
	public void tick() {
		super.tick();
		this.refreshBox();
		if (this.level().isClientSide()) {
			if (this.interpolation.hasActiveInterpolation()) this.interpolation.interpolate();
			this.tickWheels();
			return;
		}
		if (!(this.level() instanceof ServerLevel sl)) return;

		ServerPlayer driver = null;
		for (Entity p : this.getPassengers()) {
			if (p instanceof ServerPlayer sp) { driver = sp; break; }
		}
		this.tickBoarded(sl);

		Vec3 v = this.getDeltaMovement();
		Vec3 fwd = this.heading();
		boolean grounded = this.onGround();
		double accel = 0.0;
		float turn = 0.0F;
		if (driver != null) {
			Input in = driver.getLastClientInput();
			if (in != null) {
				if (in.forward()) accel += in.sprint() ? ACCEL_DASH : ACCEL;
				if (in.backward()) accel -= ACCEL_BACK;
				if (in.left()) turn -= 1.0F;
				if (in.right()) turn += 1.0F;
			}
		}
		double hSpeedNow = Math.sqrt(v.x * v.x + v.z * v.z);
		if (turn != 0.0F) {
			this.setYRot(this.getYRot() + turn * (3.5F + 5.0F * (float) Math.min(1.0, hSpeedNow / 0.3)));
			fwd = this.heading();
		}
		// 慣性: 進行方向の速度は残し、横滑りは強く減衰（車輪のグリップ）
		double along = v.x * fwd.x + v.z * fwd.z;
		double px = v.x - fwd.x * along, pz = v.z - fwd.z * along;
		double grip = grounded ? 0.55 : 0.97;
		double fr = grounded ? (driver != null ? FRICTION_DRIVEN : FRICTION_FREE) : 0.99;
		if (grounded) along += accel; else along += accel * 0.25;
		along *= fr;
		double nx = fwd.x * along + px * grip, nz = fwd.z * along + pz * grip;
		// 坂を下ると加速
		if (grounded && !Double.isNaN(this.lastY)) {
			double drop = this.lastY - this.getY();
			if (drop > 0.02 && hSpeedNow > 0.02) {
				double m = 1.0 + Math.min(0.12, drop * 0.9);
				nx *= m; nz *= m;
			}
		}
		this.lastY = this.getY();
		double sp = Math.sqrt(nx * nx + nz * nz);
		if (sp > MAX_SPEED) { nx *= MAX_SPEED / sp; nz *= MAX_SPEED / sp; sp = MAX_SPEED; }
		// 上向きの速度は持たない（外力・噴射・殴りで浮かない）。毎tick必ず重力で落とす。
		double vy = Math.max(-3.9, Math.min(v.y, 0.0) - GRAVITY);
		if (this.isInWater()) { nx *= 0.8; nz *= 0.8; vy = -0.03; }
		this.setDeltaMovement(nx, vy, nz);

		double preSpeed = Math.sqrt(nx * nx + nz * nz);
		Vec3 travel = preSpeed > 1.0E-4 ? new Vec3(nx / preSpeed, 0.0, nz / preSpeed) : fwd;
		this.checkEntities(sl, travel, preSpeed, driver);
		boolean shelfAhead = preSpeed > CRASH_SPEED * 0.8 && this.shelfAhead(sl, travel);
		this.move(MoverType.SELF, this.getDeltaMovement());
		if (this.horizontalCollision && preSpeed > CRASH_SPEED) {
			this.crash(sl, travel, preSpeed, null, shelfAhead, driver);
		}

		if (driver != null && preSpeed > 0.2 && this.tickCount - this.lastRideEvent >= RIDE_EVENT_INTERVAL) {
			this.lastRideEvent = this.tickCount;
			Fx.prank(sl, PrankType.CART_RIDE, this.position(), driver.getUUID(), null, (float) Mth.clamp(preSpeed * 2.0, 0.5, 2.0), "");
		}
		if (preSpeed > 0.08 && this.tickCount % 10 == 0) {
			Fx.sound(sl, this.position(), ModSounds.CART_ROLL, (float) Math.min(1.0, preSpeed * 1.6), 0.8F + (float) preSpeed * 0.5F);
		}
		this.hitCooldown.replaceAll((k, t) -> t - 1);
		this.hitCooldown.values().removeIf(t -> t <= 0);
	}

	/** 進行方向に商品棚があるか（衝突前に見ておく）。 */
	private boolean shelfAhead(ServerLevel sl, Vec3 dir) {
		Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
		double reach = 0.9 + Math.sqrt(this.getDeltaMovement().x * this.getDeltaMovement().x + this.getDeltaMovement().z * this.getDeltaMovement().z);
		for (double s : new double[] {0.0, 0.4, -0.4}) {
			for (double h : new double[] {0.3, 0.9}) {
				BlockPos bp = BlockPos.containing(this.getX() + dir.x * reach + side.x * s, this.getY() + h, this.getZ() + dir.z * reach + side.z * s);
				if (sl.getBlockState(bp).getBlock() instanceof ProductShelfBlock) return true;
			}
		}
		return false;
	}

	private void checkEntities(ServerLevel sl, Vec3 dir, double speed, ServerPlayer driver) {
		if (speed < 0.1) return;
		AABB box = this.getBoundingBox().inflate(0.15, 0.0, 0.15).move(dir.scale(0.25));
		List<Entity> list = sl.getEntities(this, box, e -> e instanceof LivingEntity && e.isAlive() && e.getVehicle() != this && !this.hasPassenger(e));
		for (Entity e : list) {
			if (e == driver || this.hitCooldown.containsKey(e.getUUID())) continue;
			if (speed < CRASH_SPEED && e instanceof Mob mob && !(e instanceof Player) && this.getPassengers().size() < 2 && !mob.isPassenger()) {
				// 低速なら押し込まれてカゴに乗る
				if (mob.startRiding(this)) {
					this.boarded.put(mob.getUUID(), this.tickCount);
					Fx.sound(sl, this.position(), ModSounds.CART_ROLL, 0.6F, 1.4F);
					continue;
				}
			}
			if (speed >= CRASH_SPEED * 0.75) {
				this.hitCooldown.put(e.getUUID(), 20);
				this.crash(sl, dir, speed, e, false, driver);
			}
		}
	}

	/** 衝突処理。victim を吹き飛ばし CART_CRASH を出す。shelf=true なら進行方向の棚を崩壊させる。 */
	private void crash(ServerLevel sl, Vec3 dir, double speed, Entity victim, boolean shelf, ServerPlayer driver) {
		if (victim == null && this.tickCount - this.lastCrashTick < 10) return;
		if (victim == null) this.lastCrashTick = this.tickCount;
		UUID actor = driver != null ? driver.getUUID() : Fx.nearestActor(sl, this.position(), 24.0);
		Vec3 at = victim != null ? victim.position() : this.position().add(dir.scale(0.7)).add(0.0, 0.5, 0.0);
		float intensity = (float) Mth.clamp(speed * 3.0, 0.6, 3.0);
		if (victim != null) {
			victim.setDeltaMovement(dir.x * (0.5 + speed * 1.2), 0.45 + speed * 0.4, dir.z * (0.5 + speed * 1.2));
			victim.hurtMarked = true;
		}
		Fx.particles(sl, ParticleTypes.CRIT, at, 24, 0.4, 0.4, 0.4, 0.4);
		Fx.particles(sl, ParticleTypes.ELECTRIC_SPARK, at, 10, 0.3, 0.3, 0.3, 0.3);
		Fx.sound(sl, at, ModSounds.CRASH, 1.2F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
		Fx.prank(sl, PrankType.CART_CRASH, at, actor, victim, intensity, "");
		if (shelf) {
			ProductShelfBlock.collapseNear(sl, at.add(dir.scale(0.4)), actor, intensity);
		}
		if (victim == null) {
			// 壁にぶつかった: 速度を落とし、勢いがあれば運転手が前に放り出される
			Vec3 v = this.getDeltaMovement();
			this.setDeltaMovement(-dir.x * 0.15, v.y, -dir.z * 0.15);
			if (driver != null && speed > 0.55) {
				driver.stopRiding();
				driver.setDeltaMovement(dir.x * speed * 0.9, 0.35, dir.z * speed * 0.9);
				driver.hurtMarked = true;
			}
		} else {
			Vec3 v = this.getDeltaMovement();
			this.setDeltaMovement(v.x * 0.6, v.y, v.z * 0.6);
		}
	}

	/** カゴの mob は一定時間でぽいっと放り出す。 */
	private void tickBoarded(ServerLevel sl) {
		for (Entity p : List.copyOf(this.getPassengers())) {
			if (p instanceof Player) continue;
			Integer t = this.boarded.get(p.getUUID());
			if (t == null) { this.boarded.put(p.getUUID(), this.tickCount); continue; }
			if (this.tickCount - t > MOB_RIDE_LIMIT) {
				p.stopRiding();
				Vec3 h = this.heading();
				p.setDeltaMovement(h.x * 0.5, 0.4, h.z * 0.5);
				p.hurtMarked = true;
				this.boarded.remove(p.getUUID());
			}
		}
	}
}
