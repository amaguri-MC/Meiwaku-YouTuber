package dev.meiwaku.camera.drone;

import dev.meiwaku.camera.rec.CameraService;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * ドローン（小さなクアッドコプター）。サーバーが動かす。操縦者（DroneService が管理）の入力で3D移動し、
 * 速い速度で壁や実体にぶつかると墜落してアイテムに戻る。置いただけの間は地面に待機し、電池がゆっくり戻る。
 */
public class DroneEntity extends Entity {
	private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);

	private UUID owner;
	private UUID pilot;
	private int battery = DroneMath.BATTERY_TICKS;
	private Vec3 vel = Vec3.ZERO;
	private int inFwd, inStrafe, inUp;
	private float inYaw, inPitch;
	private int ticks;
	private int lastShot = -DroneMath.SHOT_INTERVAL;

	public DroneEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	// ---------------------------------------------------------------- 基本設定
	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		String o = input.getStringOr("Owner", "");
		try { this.owner = o.isEmpty() ? null : UUID.fromString(o); } catch (IllegalArgumentException e) { this.owner = null; }
		this.battery = input.getIntOr("Battery", DroneMath.BATTERY_TICKS);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (owner != null) output.putString("Owner", owner.toString());
		output.putInt("Battery", battery);
	}

	@Override
	public InterpolationHandler getInterpolation() { return interpolation; }

	@Override
	public boolean isPickable() { return true; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public ItemStack getPickResult() { return new ItemStack(DroneRegistry.DRONE_ITEM); }

	public UUID owner() { return owner; }

	public void setOwner(UUID owner) { this.owner = owner; }

	public UUID pilot() { return pilot; }

	public void setPilot(UUID pilot) {
		this.pilot = pilot;
		this.vel = Vec3.ZERO;
		this.inFwd = this.inStrafe = this.inUp = 0;
	}

	public int battery() { return battery; }

	public void setInput(int fwd, int strafe, int up, float yaw, float pitch) {
		this.inFwd = clamp1(fwd);
		this.inStrafe = clamp1(strafe);
		this.inUp = clamp1(up);
		if (Float.isFinite(yaw)) this.inYaw = yaw;
		if (Float.isFinite(pitch)) this.inPitch = Math.max(-90.0F, Math.min(90.0F, pitch));
	}

	private static int clamp1(int v) { return Math.max(-1, Math.min(1, v)); }

	// ---------------------------------------------------------------- 操作
	/** Shift+右クリック: カメラを持っていれば操縦、そうでなければ回収。ふつうの右クリックは何もしない。 */
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (!player.isShiftKeyDown()) return InteractionResult.PASS;
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
		if (sp.getMainHandItem().getItem() == dev.meiwaku.camera.CameraItems.CAMERA
			|| sp.getOffhandItem().getItem() == dev.meiwaku.camera.CameraItems.CAMERA) {
			DroneService.toggle(sp, this);
		} else if (this.pilot == null) {
			this.pickUp(sp);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** 殴ると回収。操縦中は壊れない。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.pilot != null) return false;
		if (source.getEntity() instanceof ServerPlayer sp) {
			this.pickUp(sp);
			return true;
		}
		return false;
	}

	private void pickUp(ServerPlayer p) {
		ItemStack st = new ItemStack(DroneRegistry.DRONE_ITEM);
		if (!p.getAbilities().instabuild || !p.getInventory().contains(st)) {
			if (!p.getInventory().add(st)) p.drop(st, false);
		}
		this.discard();
	}

	// ---------------------------------------------------------------- 毎tick
	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.interpolation.interpolate();
			return;
		}
		ServerLevel sl = (ServerLevel) this.level();
		ticks++;
		ServerPlayer p = pilot == null ? null : sl.getServer().getPlayerList().getPlayer(pilot);
		if (p == null || DroneService.droneOf(p) != this) {
			pilot = null;
			idle(sl);
			return;
		}
		if (--battery <= 0) {
			battery = 0;
			p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("ドローンの電池が切れた！"));
			DroneService.stop(p);
			return;
		}

		// 速度（入力 → 目標へなめらかに）
		double[] t = DroneMath.target(inFwd, inStrafe, inUp, inYaw);
		double[] v = DroneMath.smooth(new double[] { vel.x, vel.y, vel.z }, t);
		vel = new Vec3(v[0], v[1], v[2]);
		double speedBefore = DroneMath.speed(v);
		this.setYRot(inYaw);
		this.setXRot(inPitch);

		this.move(MoverType.SELF, vel);
		boolean blocked = this.horizontalCollision || this.verticalCollision;
		boolean hitEntity = false;
		if (speedBefore >= DroneMath.CRASH_SPEED * 0.5) {
			List<Entity> near = sl.getEntities(this, this.getBoundingBox().inflate(0.12),
				e -> e.isAlive() && e != p && e.isPickable() && !(e instanceof ItemEntity) && !(e instanceof DroneEntity));
			if (!near.isEmpty()) {
				hitEntity = true;
				for (Entity e : near) e.push(vel.scale(0.6));
			}
		}
		if (DroneMath.crashes(speedBefore, blocked || hitEntity)) {
			crash(sl, p, speedBefore);
			return;
		}
		if (blocked || hitEntity) vel = Vec3.ZERO; // ゆっくりぶつかっただけなら止まる

		// 高さと距離の上限
		double y = DroneMath.clampHeight(this.getY(), p.getY());
		double[] pos = DroneMath.clampRange(p.getX(), p.getY(), p.getZ(), this.getX(), y, this.getZ());
		if (pos[0] != this.getX() || pos[1] != this.getY() || pos[2] != this.getZ()) this.setPos(pos[0], pos[1], pos[2]);

		if (ticks % 10 == 0) {
			sl.playSound(null, this.getX(), this.getY(), this.getZ(), DroneRegistry.PROP, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
		shot(sl, p);
	}

	/** 操縦されていないとき: 空中なら落ちて着地、電池が戻る。 */
	private void idle(ServerLevel sl) {
		if (battery < DroneMath.BATTERY_TICKS) battery = Math.min(DroneMath.BATTERY_TICKS, battery + 2);
		this.setDeltaMovement(Vec3.ZERO);
		if (!this.onGround()) {
			vel = new Vec3(0.0, Math.max(-0.5, vel.y - 0.04), 0.0);
			this.move(MoverType.SELF, vel);
			if (this.verticalCollision) vel = Vec3.ZERO;
		} else {
			vel = Vec3.ZERO;
		}
	}

	/** 上空（地面から 8 ブロック以上）で録画中なら 5 秒ごとに空撮の撮れ高を出す。 */
	private void shot(ServerLevel sl, ServerPlayer p) {
		if (ticks - lastShot < DroneMath.SHOT_INTERVAL || !CameraService.isRecording(p)) return;
		Vec3 from = this.position();
		Vec3 to = from.add(0.0, -DroneMath.SHOT_HEIGHT, 0.0);
		if (sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) return;
		lastShot = ticks;
		Vec3 ahead = from.add(this.getLookAngle().scale(2.0));
		PrankEvents.fire(new PrankEvent(sl, PrankType.DRONE_SHOT, ahead, p.getUUID(), null, 1.0F, ""));
	}

	/** 墜落: 煙と部品が散り、DRONE_CRASH を出し、ドローンはアイテムに戻る。 */
	private void crash(ServerLevel sl, ServerPlayer p, double speed) {
		Vec3 at = this.position().add(0.0, 0.1, 0.0);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 14, 0.25, 0.15, 0.25, 0.04);
		sl.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 20, 0.3, 0.2, 0.3, 0.06);
		sl.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 6, 0.2, 0.1, 0.2, 0.05);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.3, 0.2, 0.3, 0.2);
		sl.playSound(null, at.x, at.y, at.z, DroneRegistry.CRASH, SoundSource.NEUTRAL, 1.2F, 1.0F);
		scatter(sl, new ItemStack(Items.IRON_NUGGET, 2 + this.random.nextInt(3)));
		scatter(sl, new ItemStack(Items.REDSTONE, 1 + this.random.nextInt(2)));
		scatter(sl, new ItemStack(Items.COPPER_INGOT, 1));
		scatter(sl, new ItemStack(DroneRegistry.DRONE_ITEM));
		float intensity = (float) Math.max(1.0, Math.min(2.5, speed / DroneMath.CRASH_SPEED));
		PrankEvents.fire(new PrankEvent(sl, PrankType.DRONE_CRASH, at, p == null ? owner : p.getUUID(), null, intensity, ""));
		if (p != null) DroneService.stop(p);
		this.discard();
	}

	private void scatter(ServerLevel sl, ItemStack stack) {
		ItemEntity ie = this.spawnAtLocation(sl, stack);
		if (ie != null) {
			ie.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.3, 0.15 + this.random.nextDouble() * 0.15, (this.random.nextDouble() - 0.5) * 0.3);
		}
	}
}
