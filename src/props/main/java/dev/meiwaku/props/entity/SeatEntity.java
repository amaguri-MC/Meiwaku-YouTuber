package dev.meiwaku.props.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** 見えない座席。座面の位置に出して乗せる。降りたら（誰もいなくなったら）消える。 */
public class SeatEntity extends Entity {
	/** 座面から足元までの距離（ヒト型）。 */
	private static final double SIT_DROP = 0.6;
	private int emptyTicks;

	public SeatEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (this.getPassengers().isEmpty()) {
			if (++this.emptyTicks > 3) this.discard();
		} else {
			this.emptyTicks = 0;
		}
	}

	/**
	 * 乗り手の「お尻」をこの座標（座面）に置く。positionRider は (ridingPosition - 乗り手の取り付け点) に足元を置くので、
	 * 取り付け点を足しておけば足元は座面の SIT_DROP 下になる（ヒト型の座りポーズでお尻が座面に来る高さ）。
	 */
	@Override
	public Vec3 getPassengerRidingPosition(Entity passenger) {
		return this.position().add(0.0, -SIT_DROP, 0.0).add(passenger.getVehicleAttachmentPoint(this));
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().isEmpty();
	}

	@Override
	public boolean isPickable() { return false; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public boolean isInvisible() { return true; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
}
