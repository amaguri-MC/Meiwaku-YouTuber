package dev.meiwaku.camera.stand;

import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.rec.CameraService;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * カメラスタンド（三脚に固定カメラ）。置いた時のプレイヤーの向きで固定。
 * 右クリックで SD カードを差し込む／しゃがみ＋素手の右クリックで取り出す／しゃがみ＋手に何か持って右クリックで向きを今の視線に合わせ直す。
 * 録画は遠隔録画ボタン（{@link RemoteButtonItem}）で始める。殴ると壊れてアイテムに戻る（中の SD も落とす）。
 */
public class CameraStandEntity extends Entity {
	/** カメラの高さ（足元から）。 */
	public static final double CAM_HEIGHT = 1.0;
	/** レンズの前面からさらに前へ出す距離（カメラ本体・三脚が映り込まないように）。 */
	public static final double CAM_FORWARD = 0.4;
	private static final EntityDataAccessor<Boolean> DATA_REC = SynchedEntityData.defineId(CameraStandEntity.class, EntityDataSerializers.BOOLEAN);

	private UUID owner;
	private String ownerName = "";
	private ItemStack sd = ItemStack.EMPTY;
	private double fall;

	public CameraStandEntity(EntityType<?> type, Level level) {
		super(type, level);
	}

	// ---------------------------------------------------------------- 基本設定
	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_REC, false);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		String o = input.getStringOr("Owner", "");
		try { this.owner = o.isEmpty() ? null : UUID.fromString(o); } catch (IllegalArgumentException e) { this.owner = null; }
		this.ownerName = input.getStringOr("OwnerName", "");
		this.sd = input.read("Sd", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (owner != null) output.putString("Owner", owner.toString());
		output.putString("OwnerName", ownerName);
		if (!sd.isEmpty()) output.store("Sd", ItemStack.CODEC, sd);
	}

	@Override
	public boolean isPickable() { return true; }

	@Override
	public boolean isPushable() { return false; }

	@Override
	public ItemStack getPickResult() { return new ItemStack(StandRegistry.STAND_ITEM); }

	public UUID owner() { return owner; }

	public String ownerName() { return ownerName; }

	public void setOwner(UUID owner, String name) {
		this.owner = owner;
		this.ownerName = name == null ? "" : name;
	}

	/** 差し込まれている SD（無ければ空）。録画中は同じ実体を保つこと（録画側が同一性で抜かれたかを見る）。 */
	public ItemStack sd() { return sd; }

	public boolean isRecording() { return this.entityData.get(DATA_REC); }

	public void setRecording(boolean on) { this.entityData.set(DATA_REC, on); }

	/** 録画カメラの位置（カメラ本体の中心の高さ、レンズの前面より前）。 */
	public Vec3 cameraPos() {
		double r = Math.toRadians(getYRot());
		return new Vec3(getX() - Math.sin(r) * CAM_FORWARD, getY() + CAM_HEIGHT, getZ() + Math.cos(r) * CAM_FORWARD);
	}

	public static float clampPitch(float pitch) { return Math.max(-60.0F, Math.min(60.0F, pitch)); }

	// ---------------------------------------------------------------- 操作
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getMainHandItem();
		// リモコンとカメラは常に PASS（スタンドを狙ったままでも Item#use が呼ばれて録画の開始/停止ができるように）
		if (held.getItem() == StandRegistry.REMOTE_BUTTON || held.getItem() == CameraItems.CAMERA) return InteractionResult.PASS;
		boolean holdsSd = held.getItem() == CameraItems.SD_CARD;
		// クライアントは SUCCESS を返すと Item#use をサーバーに送らない。このスタンドが処理する操作のときだけ SUCCESS にする
		if (this.level().isClientSide()) return (holdsSd || player.isShiftKeyDown()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
		if (holdsSd && sd.isEmpty()) {
			ItemStack one = held.copy();
			one.setCount(1);
			held.shrink(1);
			this.sd = one;
			dev.meiwaku.core.Meiwaku.LOG.info("スタンドにSDをセット stand={} owner={}", this.getUUID(), this.owner);
			sp.sendOverlayMessage(Component.translatable("meiwaku.camera.stand.sd_in"));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (!sp.isShiftKeyDown()) {
			if (holdsSd) sp.sendOverlayMessage(Component.translatable("meiwaku.camera.stand.sd_already"));
			return holdsSd ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
		}
		if (held.isEmpty() && !sd.isEmpty()) {
			CameraService.stopStand(this); // 録画中なら先に保存してから抜く
			ItemStack out = this.sd;
			this.sd = ItemStack.EMPTY;
			if (!sp.getInventory().add(out)) sp.drop(out, false);
			sp.sendOverlayMessage(Component.translatable("meiwaku.camera.stand.sd_out"));
			return InteractionResult.SUCCESS_SERVER;
		}
		// しゃがみ + 手に何か持って右クリック: 今の視線方向に合わせ直す
		this.setYRot(sp.getYRot());
		this.setXRot(clampPitch(sp.getXRot()));
		sp.sendOverlayMessage(Component.translatable("meiwaku.camera.stand.aimed"));
		return InteractionResult.SUCCESS_SERVER;
	}

	/** 殴ると壊れてアイテムに戻る（中の SD も落とす）。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof Player)) return false;
		CameraService.stopStand(this);
		this.spawnAtLocation(level, new ItemStack(StandRegistry.STAND_ITEM));
		if (!sd.isEmpty()) {
			this.spawnAtLocation(level, this.sd);
			this.sd = ItemStack.EMPTY;
		}
		this.discard();
		return true;
	}

	// ---------------------------------------------------------------- 毎tick
	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (!this.onGround()) { // 足場が消えたら落ちる
			fall = Math.min(fall + 0.04, 0.6);
			this.move(MoverType.SELF, new Vec3(0.0, -fall, 0.0));
		} else {
			fall = 0.0;
		}
	}
}
