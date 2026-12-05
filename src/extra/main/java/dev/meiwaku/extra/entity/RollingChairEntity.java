package dev.meiwaku.extra.entity;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraItems;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * キャスター付きのオフィスチェア。乗って WASD でスイスイ（慣性あり・床の摩擦で滑り方が変わる。スライム床だとさらに滑る）、
 * ジャンプキーで高速回転（視点がぐるぐる回り、終わると目が回る）。速度が出ていると実体や他の椅子にぶつかってガシャン。
 * サーバーが物理を計算する（クライアントは位置を受け取って描画するだけ）。
 */
public class RollingChairEntity extends Entity {
	private static final double ACCEL = 0.05;
	private static final double ACCEL_SPRINT = 0.08;
	private static final double MAX_SPEED = 1.3;
	private static final double CRASH_SPEED = 0.38;
	private static final int SPIN_TICKS = 50;
	private static final int SPIN_COOLDOWN = 20 * 5;
	private static final int RACE_COOLDOWN = 20 * 10;
	private static final double RACE_DISTANCE = 24.0;

	private int spinTicks;
	private long lastSpinEvent = -100000L;
	private long lastRaceEvent = -100000L;
	private double raceDistance;
	private final Map<UUID, Long> hitCooldown = new HashMap<>();

	public RollingChairEntity(EntityType<?> type, Level level) {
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
	public boolean isPickable() { return true; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public float maxUpStep() { return 0.6F; }

	@Override
	protected boolean canAddPassenger(Entity passenger) { return this.getPassengers().isEmpty(); }

	@Override
	public ItemStack getPickResult() { return new ItemStack(ExtraItems.ROLLING_CHAIR); }

	/** 足元がちょうどその位置に来るよう、乗り手の取り付け点を足しておく（props のカートと同じ方式）。 */
	@Override
	public Vec3 getPassengerRidingPosition(Entity passenger) {
		return this.position().add(0.0, 0.2, 0.0).add(passenger.getVehicleAttachmentPoint(this));
	}

	// ---------------------------------------------------------------- 操作
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (player.isSecondaryUseActive()) {
			this.ejectPassengers();
			if (!player.getAbilities().instabuild) {
				ItemStack st = new ItemStack(ExtraItems.ROLLING_CHAIR);
				if (!player.getInventory().add(st)) player.drop(st, false);
			}
			this.discard();
			return InteractionResult.SUCCESS_SERVER;
		}
		if (player.isPassenger() || !this.getPassengers().isEmpty()) return InteractionResult.PASS;
		if (player.startRiding(this)) {
			this.setYRot(player.getYRot());
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}

	/** 殴ると転がる。壊れない。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (attacker instanceof Player p && !this.hasPassenger(p)) {
			Vec3 look = p.getLookAngle();
			Vec3 dir = new Vec3(look.x, 0.0, look.z);
			if (dir.lengthSqr() > 1.0E-4) {
				dir = dir.normalize();
				this.setDeltaMovement(this.getDeltaMovement().add(dir.scale(0.6)));
			}
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- 毎 tick
	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

		ServerPlayer driver = null;
		for (Entity p : this.getPassengers()) {
			if (p instanceof ServerPlayer sp) { driver = sp; break; }
		}
		long now = sl.getGameTime();
		boolean grounded = this.onGround();
		Vec3 v = this.getDeltaMovement();
		double ax = 0.0, az = 0.0;
		if (driver != null) {
			Input in = driver.getLastClientInput();
			if (in != null) {
				double f = (in.forward() ? 1.0 : 0.0) - (in.backward() ? 1.0 : 0.0);
				double s = (in.left() ? 1.0 : 0.0) - (in.right() ? 1.0 : 0.0);
				double yaw = Math.toRadians(driver.getYRot());
				double fx = -Math.sin(yaw), fz = Math.cos(yaw);   // 正面
				double lx = Math.cos(yaw), lz = Math.sin(yaw);    // 左手
				double len = Math.sqrt(f * f + s * s);
				if (len > 0.0) {
					double a = (in.sprint() ? ACCEL_SPRINT : ACCEL) * (grounded ? 1.0 : 0.3) / Math.max(1.0, len);
					ax = (fx * f + lx * s) * a;
					az = (fz * f + lz * s) * a;
				}
				if (in.jump() && this.spinTicks == 0 && now - this.lastSpinEvent >= SPIN_COOLDOWN) this.startSpin(sl, driver, now);
			}
		}
		// 慣性: 床の摩擦（通常 0.6、氷 0.98、スライム床 0.995）が大きいほど減衰が小さい
		float floorFriction = grounded ? this.getBlockStateOn().getBlock().getFriction() : 0.6F;
		double damp = Math.max(0.8, Math.min(0.9985, 0.90 + (floorFriction - 0.6) * 0.25));
		double nx = (v.x + ax) * damp, nz = (v.z + az) * damp;
		double sp = Math.sqrt(nx * nx + nz * nz);
		if (sp > MAX_SPEED) { nx *= MAX_SPEED / sp; nz *= MAX_SPEED / sp; sp = MAX_SPEED; }
		this.setDeltaMovement(nx, v.y, nz);
		this.applyGravity();

		this.tickSpin(sl, driver);

		Vec3 travel = sp > 1.0E-4 ? new Vec3(nx / sp, 0.0, nz / sp) : Vec3.ZERO;
		this.checkEntities(sl, travel, sp, driver, now);
		this.move(MoverType.SELF, this.getDeltaMovement());
		if (this.horizontalCollision && sp > CRASH_SPEED) {
			Fx.sound(sl, this.position(), ExtraSounds.CRASH, 1.0F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
			Fx.particles(sl, ParticleTypes.CRIT, this.position().add(travel.scale(0.5)).add(0.0, 0.5, 0.0), 12, 0.3, 0.3, 0.3, 0.3);
			Vec3 w = this.getDeltaMovement();
			this.setDeltaMovement(-w.x * 0.3, w.y, -w.z * 0.3);
		}

		if (driver != null) {
			if (this.spinTicks == 0) this.setYRot(driver.getYRot());
			this.raceDistance += sp;
			if (this.raceDistance >= RACE_DISTANCE && now - this.lastRaceEvent >= RACE_COOLDOWN) {
				this.lastRaceEvent = now;
				this.raceDistance = 0.0;
				Fx.prank(sl, PrankType.CHAIR_RACE, this.position(), driver.getUUID(), null, (float) Math.min(2.0, 0.8 + sp), "");
			} else if (this.raceDistance > RACE_DISTANCE * 2) {
				this.raceDistance = RACE_DISTANCE; // クールダウン待ちで溜め込みすぎない
			}
		} else {
			this.raceDistance = 0.0;
		}
		this.hitCooldown.replaceAll((k, t) -> t - 1L);
		this.hitCooldown.values().removeIf(t -> t <= 0L);
	}

	// ---------------------------------------------------------------- 回転
	private void startSpin(ServerLevel sl, ServerPlayer driver, long now) {
		this.spinTicks = SPIN_TICKS;
		this.lastSpinEvent = now;
		Fx.sound(sl, this.position(), ExtraSounds.CRASH, 0.3F, 2.0F);
		Fx.prank(sl, PrankType.CHAIR_SPIN, this.position(), driver.getUUID(), null, 1.0F, "");
	}

	private void tickSpin(ServerLevel sl, ServerPlayer driver) {
		if (this.spinTicks <= 0) return;
		this.spinTicks--;
		double u = (double) (SPIN_TICKS - this.spinTicks) / SPIN_TICKS;
		float rate = (float) (8.0 + 24.0 * Math.sin(Math.PI * u));  // 8〜32 度/tick（0.4〜1.6 回転/秒×…ぐるぐる）
		this.setYRot(this.getYRot() + rate);
		if (driver != null) {
			driver.connection.send(new ClientboundPlayerRotationPacket(rate, true, 0.0F, true));
			if (this.spinTicks == 0) driver.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 6, 0, true, false));
		}
	}

	// ---------------------------------------------------------------- 衝突
	private void checkEntities(ServerLevel sl, Vec3 dir, double speed, ServerPlayer driver, long now) {
		if (speed < CRASH_SPEED * 0.8) return;
		AABB box = this.getBoundingBox().inflate(0.2, 0.0, 0.2).move(dir.scale(0.3));
		List<Entity> list = sl.getEntities(this, box, e -> e.isAlive() && !this.hasPassenger(e) && e.getVehicle() != this
			&& (e instanceof LivingEntity || e instanceof RollingChairEntity));
		for (Entity e : list) {
			if (e == driver || this.hitCooldown.containsKey(e.getUUID())) continue;
			this.hitCooldown.put(e.getUUID(), 20L);
			this.crash(sl, dir, speed, e, driver);
		}
	}

	/** ガシャン！ ぶつかった相手を弾き飛ばす（NPC は転ぶ）。 */
	private void crash(ServerLevel sl, Vec3 dir, double speed, Entity victim, ServerPlayer driver) {
		Vec3 at = victim.position().add(0.0, 0.5, 0.0);
		victim.setDeltaMovement(dir.x * (0.4 + speed), 0.3 + speed * 0.3, dir.z * (0.4 + speed));
		victim.hurtMarked = true;
		Fx.particles(sl, ParticleTypes.CRIT, at, 20, 0.4, 0.4, 0.4, 0.4);
		Fx.particles(sl, ParticleTypes.ELECTRIC_SPARK, at, 8, 0.3, 0.3, 0.3, 0.3);
		Fx.sound(sl, at, ExtraSounds.CRASH, 1.2F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
		if (victim instanceof MeiwakuNpc npc) npc.react(Reaction.SLIP_FALL, driver != null ? driver : victim);
		Vec3 v = this.getDeltaMovement();
		this.setDeltaMovement(v.x * 0.45, v.y, v.z * 0.45);
	}
}
