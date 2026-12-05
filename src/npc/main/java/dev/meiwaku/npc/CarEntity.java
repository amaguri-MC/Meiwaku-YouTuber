package dev.meiwaku.npc;

import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.npc.logic.NpcSkins;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 箱型の車。lane の地点を順に走る（最後→最初に戻る）。乗れない・殴っても壊れない（/kill は効く）。
 * 前方8ブロックにプレイヤー/NPC がいればクラクション＋減速して止まる。
 * 3ブロック以内に急に飛び出されたら止まりきれず「はねる」。
 */
public class CarEntity extends PathfinderMob {
	private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);

	/** 巡航速度（ブロック/tick。0.36 = 約 7 ブロック/秒）。 */
	static final double V_MAX = 0.36;
	static final double ACCEL = 0.012;
	static final double BRAKE = 0.045;
	static final double LOOK_AHEAD = 8.0;
	/** 車体の前端（中心から）。 */
	static final double NOSE = 1.8;

	private final List<BlockPos> lane = new ArrayList<>();
	private int laneIdx;
	private double speed;
	private int honkCooldown;
	private int brakeSoundCooldown;
	private int stopTicks;
	private int hitCooldown;
	private Set<UUID> seenAhead = new HashSet<>();

	public CarEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		this.xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.STEP_HEIGHT, 1.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COLOR, 0);
	}

	public int colorIndex() { return entityData.get(DATA_COLOR); }

	public void setColorIndex(int c) { entityData.set(DATA_COLOR, Math.floorMod(c, NpcSkins.CAR_COLORS)); }

	public void setLane(List<BlockPos> points) {
		lane.clear();
		for (BlockPos p : points) lane.add(p.immutable());
		laneIdx = lane.size() > 1 ? 1 : 0;
	}

	// ---------------------------------------------------------------- 性質

	@Override
	public boolean removeWhenFarAway(double distSq) { return false; }

	@Override
	public boolean requiresCustomPersistence() { return true; }

	/** 乗れない。人や NPC に押されて動かない。 */
	@Override
	public boolean isPushable() { return false; }

	/** 車体は固い（プレイヤーは通り抜けられず、屋根に乗れる）。 */
	@Override
	public boolean canBeCollidedWith(Entity other) { return true; }

	/** 殴っても壊れない。/kill などの無敵貫通ダメージだけ通す。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("color", colorIndex());
		out.putInt("laneIdx", laneIdx);
		int[] a = new int[lane.size() * 3];
		for (int i = 0; i < lane.size(); i++) {
			a[i * 3] = lane.get(i).getX();
			a[i * 3 + 1] = lane.get(i).getY();
			a[i * 3 + 2] = lane.get(i).getZ();
		}
		out.putIntArray("lane", a);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		setColorIndex(in.getIntOr("color", 0));
		lane.clear();
		in.getIntArray("lane").ifPresent(a -> {
			for (int i = 0; i + 2 < a.length; i += 3) lane.add(new BlockPos(a[i], a[i + 1], a[i + 2]));
		});
		laneIdx = lane.isEmpty() ? 0 : Math.floorMod(in.getIntOr("laneIdx", 0), lane.size());
	}

	// ---------------------------------------------------------------- 走行

	@Override
	public void tick() {
		super.tick();
		// 見た目の向きは常に進行方向（体の向きを頭に合わせる）
		this.yBodyRot = getYRot();
		this.yHeadRot = getYRot();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (honkCooldown > 0) honkCooldown--;
		if (brakeSoundCooldown > 0) brakeSoundCooldown--;
		if (hitCooldown > 0) hitCooldown--;
		if (lane.isEmpty()) { halt(); return; }

		BlockPos tgt = lane.get(laneIdx);
		double dx = tgt.getX() + 0.5 - getX();
		double dz = tgt.getZ() + 0.5 - getZ();
		if (dx * dx + dz * dz < 1.5 * 1.5) {
			laneIdx = (laneIdx + 1) % lane.size();
			tgt = lane.get(laneIdx);
			dx = tgt.getX() + 0.5 - getX();
			dz = tgt.getZ() + 0.5 - getZ();
		}
		// 進行方向へ旋回（急旋回は減速）
		float want = (float) (Mth.atan2(-dx, dz) * (180.0 / Math.PI));
		float diff = Mth.wrapDegrees(want - getYRot());
		setYRot(getYRot() + Mth.clamp(diff, -7.0F, 7.0F));
		double rad = Math.toRadians(getYRot());
		Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);

		double vt = V_MAX;
		if (Math.abs(diff) > 30) vt = Math.min(vt, 0.10);
		if (stopTicks > 0) { stopTicks--; vt = 0; }

		// 前方の人・NPC
		Set<UUID> nowSeen = new HashSet<>();
		LivingEntity nearest = null;
		double nearestD = Double.MAX_VALUE;
		LivingEntity suddenHit = null;
		Vec3 pos = position();
		Vec3 far = pos.add(fwd.scale(NOSE + LOOK_AHEAD));
		AABB box = new AABB(Math.min(pos.x, far.x) - 1.8, getY() - 1.0, Math.min(pos.z, far.z) - 1.8,
			Math.max(pos.x, far.x) + 1.8, getY() + 2.4, Math.max(pos.z, far.z) + 1.8);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::isObstacleCandidate)) {
			Vec3 rel = e.position().subtract(pos);
			double along = rel.x * fwd.x + rel.z * fwd.z;
			double side = Math.abs(rel.x * right.x + rel.z * right.z);
			double d = along - NOSE - e.getBbWidth() / 2.0; // 車の鼻先からの距離
			if (d < -2.5 || d > LOOK_AHEAD) continue;
			if (side > 1.0 + e.getBbWidth() / 2.0 + 0.25) continue;
			if (d < nearestD) { nearestD = d; nearest = e; }
			if (d > 3.0) {
				nowSeen.add(e.getUUID());
			} else if (!seenAhead.contains(e.getUUID()) && speed > 0.08 && hitCooldown <= 0 && suddenHit == null) {
				suddenHit = e; // 急に飛び出された
			}
		}
		seenAhead = nowSeen;

		if (suddenHit != null) {
			hit(level, suddenHit, fwd);
			vt = 0;
		} else if (nearest != null) {
			vt = Math.min(vt, Math.max(0.0, (nearestD - 2.6) * 0.09));
			if (honkCooldown <= 0 && nearestD < LOOK_AHEAD) honk(level, nearest);
			if (speed > 0.2 && vt < speed - 0.1 && brakeSoundCooldown <= 0) {
				level.playSound(null, getX(), getY(), getZ(), NpcSounds.CAR_BRAKE, SoundSource.NEUTRAL, 1.2F, 0.95F + getRandom().nextFloat() * 0.1F);
				brakeSoundCooldown = 50;
			}
		}

		// 速度の更新（加速はゆっくり・ブレーキは強い）
		if (speed < vt) speed = Math.min(vt, speed + ACCEL);
		else speed = Math.max(vt, speed - BRAKE);
		if (speed < 0.003) speed = 0;
		Vec3 d = getDeltaMovement();
		setDeltaMovement(fwd.x * speed, d.y, fwd.z * speed);
	}

	private boolean isObstacleCandidate(LivingEntity e) {
		if (e == this || e.isDeadOrDying()) return false;
		if (e instanceof Player p) return !p.isSpectator();
		return e instanceof NpcEntity;
	}

	private void halt() {
		speed = 0;
		Vec3 d = getDeltaMovement();
		setDeltaMovement(0, d.y, 0);
	}

	/** クラクション（＋ CAR_HONK）。 */
	private void honk(ServerLevel level, LivingEntity at) {
		honkCooldown = 60;
		level.playSound(null, getX(), getY(), getZ(), NpcSounds.CAR_HONK, SoundSource.NEUTRAL, 1.6F, 1.0F);
		UUID actor = at instanceof Player ? at.getUUID() : null;
		PrankEvents.fire(new PrankEvent(level, PrankType.CAR_HONK, position(), actor, at, 1.0F, "車"));
		if (at instanceof NpcEntity n) n.react(Reaction.STARTLED, this); // 道にいる NPC は驚く
	}

	/** 止まりきれず、はねる。大きくノックバック＋少しダメージ（CAR_HIT）。 */
	private void hit(ServerLevel level, LivingEntity victim, Vec3 fwd) {
		hitCooldown = 40;
		stopTicks = 50;
		float dmg = victim instanceof Player ? 4.0F : 6.0F;
		victim.hurtServer(level, level.damageSources().generic(), dmg);
		victim.setDeltaMovement(fwd.x * 1.5, 0.55, fwd.z * 1.5);
		victim.hurtMarked = true;
		level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.4F, 0.7F);
		level.playSound(null, getX(), getY(), getZ(), NpcSounds.CAR_HONK, SoundSource.NEUTRAL, 1.6F, 0.9F);
		level.playSound(null, getX(), getY(), getZ(), NpcSounds.CAR_BRAKE, SoundSource.NEUTRAL, 1.4F, 1.0F);
		UUID actor = victim instanceof Player ? victim.getUUID() : null;
		PrankEvents.fire(new PrankEvent(level, PrankType.CAR_HIT, victim.position(), actor, victim, 1.5F, "車"));
		if (victim instanceof NpcEntity n) n.reactInternal(Reaction.SLIP_FALL, null, true); // はねられた NPC は転がる
		NpcReactions.broadcast(level, victim.position(), 12.0, Reaction.STARTLED, victim instanceof Player ? victim : null,
			victim instanceof NpcEntity n2 ? n2 : null, 6);
	}
}
