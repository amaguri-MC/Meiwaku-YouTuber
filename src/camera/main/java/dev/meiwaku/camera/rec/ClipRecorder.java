package dev.meiwaku.camera.rec;

import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.SelfieMath;
import dev.meiwaku.camera.drone.DroneEntity;
import dev.meiwaku.camera.drone.DroneService;
import dev.meiwaku.camera.net.RecStatePayload;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.core.replay.Recording;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 1人ぶんの録画の進行（サーバースレッド専用）。毎 tick {@link #tick} で CameraFrame などを溜める。 */
final class ClipRecorder {
	/** 実体を記録する距離（カメラから）。 */
	static final double ENTITY_RANGE = 40.0;
	/** 音・ブロック変化・撮れ高・チャットの距離。 */
	static final double EVENT_RANGE = 32.0;
	/** 声の距離（話者がカメラから）。 */
	static final double VOICE_RANGE = 24.0;
	static final int MAX_BLOCK_CHANGES = 20000;
	static final int MAX_SOUNDS = 20000;
	static final int MAX_VOICE = 40000;
	static final int MAX_SNAPS_PER_FRAME = 160;
	/** カメラを手から離して止まるまで（10秒）。 */
	static final int DROP_LIMIT_TICKS = 200;
	/** 自撮りトークを記録する間隔（3秒）。 */
	static final int SELFIE_TALK_INTERVAL = 60;
	/** チャットを打ったとき「喋っていた」とみなす長さ。 */
	static final int CHAT_TALK_TICKS = 40;

	private static final Map<EntityType<?>, String> TYPE_IDS = new HashMap<>();

	final ServerPlayer player;
	final ServerLevel level;
	final Recording rec = new Recording();
	/** 記録先の SD（開始時に選んだもの）。 */
	final ItemStack sd;
	/** 開始時点の SD の使用済み tick。 */
	final int baseUsed;
	/** 開始時点の SD の残り tick。 */
	final int capacityLeft;

	/** 次に記録する tick（= ここまでに記録し終えた tick 数）。 */
	int tick;
	Vec3 camPos;
	float camYaw, camPitch;
	boolean camSelfie;

	private int notHeldTicks;
	private int lastSelfieTalk = -SELFIE_TALK_INTERVAL;
	private int chatTalkUntil;
	private int voiceTick = -1;
	private int nextKey;
	private final Map<UUID, Integer> keys = new HashMap<>();

	ClipRecorder(ServerPlayer player, ItemStack sd) {
		this.player = player;
		this.level = player.level();
		this.sd = sd;
		this.baseUsed = dev.meiwaku.camera.SdCardItem.used(sd);
		this.capacityLeft = CameraItems.SD_CAPACITY_TICKS - baseUsed;
		rec.id = UUID.randomUUID();
		rec.owner = player.getUUID();
		rec.ownerName = player.getName().getString();
		rec.dimension = level.dimension().identifier().toString();
		rec.createdEpochMs = System.currentTimeMillis();
		this.camPos = player.getEyePosition();
		this.camYaw = player.getYRot();
		this.camPitch = player.getXRot();
	}

	int remaining() { return capacityLeft - tick; }

	/** 声を1つ受け取る（サーバースレッド）。話者がカメラの近くなら格納。 */
	void addVoice(CameraService.MicFrame f, ServerPlayer speaker) {
		if (speaker.level() != level) return;
		if (f.speaker().equals(rec.owner)) voiceTick = tick;
		if (rec.voice.size() >= MAX_VOICE) return;
		if (speaker.position().distanceToSqr(camPos) > VOICE_RANGE * VOICE_RANGE) return;
		rec.voice.add(new Recording.VoiceChunk(tick, f.speaker(), speaker.getX(), speaker.getY(), speaker.getZ(), f.opus()));
	}

	void addChat(ServerPlayer sender, String text) {
		rec.chat.add(new Recording.ChatLine(tick, sender.getName().getString(), text));
		if (sender.getUUID().equals(rec.owner)) chatTalkUntil = tick + CHAT_TALK_TICKS;
	}

	void addSound(String id, double x, double y, double z, float volume, float pitch) {
		if (rec.sounds.size() >= MAX_SOUNDS) return;
		rec.sounds.add(new Recording.SoundCue(tick, id, x, y, z, volume, pitch));
	}

	/** 撮れ高イベント。32ブロック以内なら記録し、カメラ視野内で視線が通れば onCamera。 */
	void addPrank(PrankEvent e) {
		Vec3 p = e.pos();
		if (p.distanceToSqr(camPos) > EVENT_RANGE * EVENT_RANGE) return;
		boolean on = SelfieMath.inView(camPos.x, camPos.y, camPos.z, camYaw, camPitch, SelfieMath.FOV, p.x, p.y, p.z)
			&& lineOfSight(p);
		rec.tags.add(new Recording.PrankTag(tick, e.type().name(), p.x, p.y, p.z, e.intensity(), on, e.detail() == null ? "" : e.detail()));
	}

	private boolean lineOfSight(Vec3 target) {
		BlockHitResult hit = level.clip(new ClipContext(camPos, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) return true;
		return hit.getLocation().distanceToSqr(camPos) >= target.distanceToSqr(camPos) - 0.75;
	}

	boolean holdsCamera() {
		return player.getMainHandItem().getItem() == CameraItems.CAMERA || player.getOffhandItem().getItem() == CameraItems.CAMERA;
	}

	/** 1 tick 進める。止めるべきなら理由を返す。 */
	CameraService.StopReason tick() {
		if (player.isRemoved() || player.hasDisconnected()) return CameraService.StopReason.LOGOUT;
		if (!player.isAlive()) return CameraService.StopReason.DEATH;
		if (player.level() != level) return CameraService.StopReason.DIMENSION;
		if (player.isSpectator()) return CameraService.StopReason.MANUAL; // 視聴モード中は止める
		if (holdsCamera()) notHeldTicks = 0;
		else if (++notHeldTicks >= DROP_LIMIT_TICKS) return CameraService.StopReason.DROPPED;
		if (remaining() <= 0) return CameraService.StopReason.FULL;

		DroneEntity drone = DroneService.droneOf(player);
		boolean selfie = drone == null && CameraService.selfieOn(player.getUUID()) && notHeldTicks == 0;
		recordCamera(selfie, drone);
		if (tick % 2 == 0) recordEntities();

		boolean talking = voiceTick == tick || tick < chatTalkUntil;
		if (talking) {
			rec.talkTicks++;
			if (selfie && tick - lastSelfieTalk >= SELFIE_TALK_INTERVAL) {
				lastSelfieTalk = tick;
				PrankEvents.fire(PrankEvent.of(level, PrankType.SELFIE_TALK, player.getEyePosition(), player.getUUID()));
			}
		}
		if (selfie) rec.selfieTicks++;

		if (tick % 10 == 0) sendState(true);
		tick++;
		return null;
	}

	void sendState(boolean recording) {
		if (player.hasDisconnected()) return;
		ServerPlayNetworking.send(player, new RecStatePayload(recording, tick, Math.max(0, remaining()), CameraItems.SD_CAPACITY_TICKS));
	}

	private void recordCamera(boolean selfie, DroneEntity drone) {
		Vec3 eye = player.getEyePosition();
		float yaw = player.getYRot(), pitch = player.getXRot();
		SelfieMath.Pose pose;
		if (drone != null) {
			// ドローン操縦中: ドローンの位置と向きで撮る
			pose = SelfieMath.normal(drone.getX(), drone.getEyeY(), drone.getZ(), drone.getYRot(), drone.getXRot());
		} else if (selfie) {
			double len = SelfieMath.probeLength();
			Vec3 to = eye.add(SelfieMath.dirX(yaw) * len, 0.0, SelfieMath.dirZ(yaw) * len);
			BlockHitResult hit = level.clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
			double hitDist = hit.getType() == HitResult.Type.MISS ? -1.0 : hit.getLocation().distanceTo(eye);
			pose = SelfieMath.selfie(eye.x, eye.y, eye.z, yaw, SelfieMath.clipDistance(hitDist));
		} else {
			pose = SelfieMath.normal(eye.x, eye.y, eye.z, yaw, pitch);
		}
		camPos = new Vec3(pose.x(), pose.y(), pose.z());
		camYaw = pose.yaw();
		camPitch = pose.pitch();
		camSelfie = selfie;
		rec.camera.add(new Recording.CameraFrame(tick, pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch(), selfie, SelfieMath.FOV));
	}

	private static boolean wanted(Entity e) {
		if (e.isRemoved()) return false;
		if (e instanceof Player p && p.isSpectator()) return false;
		if (e instanceof LivingEntity || e instanceof ItemEntity || e instanceof VehicleEntity
			|| e instanceof FallingBlockEntity || e instanceof Projectile) return true;
		var id = EntityType.getKey(e.getType());
		return Meiwaku.MODID.equals(id.getNamespace()) && (id.getPath().equals("shopping_cart") || id.getPath().equals("drone"));
	}

	private static String typeId(Entity e) {
		return TYPE_IDS.computeIfAbsent(e.getType(), t -> EntityType.getKey(t).toString());
	}

	private int keyOf(Entity e) {
		return keys.computeIfAbsent(e.getUUID(), u -> nextKey++);
	}

	private void recordEntities() {
		AABB box = new AABB(camPos, camPos).inflate(ENTITY_RANGE);
		List<Entity> found = new ArrayList<>(level.getEntities((Entity) null, box, ClipRecorder::wanted));
		found.removeIf(e -> e.position().distanceToSqr(camPos) > ENTITY_RANGE * ENTITY_RANGE && e != player);
		found.sort((a, b) -> {
			if (a == player) return b == player ? 0 : -1;
			if (b == player) return 1;
			return Double.compare(a.position().distanceToSqr(camPos), b.position().distanceToSqr(camPos));
		});
		if (found.size() > MAX_SNAPS_PER_FRAME) found = found.subList(0, MAX_SNAPS_PER_FRAME);
		Set<UUID> present = new HashSet<>();
		for (Entity e : found) present.add(e.getUUID());
		List<Recording.EntitySnap> snaps = new ArrayList<>(found.size());
		for (Entity e : found) snaps.add(snap(e, present));
		rec.frames.add(new Recording.EntityFrame(tick, snaps));
	}

	private Recording.EntitySnap snap(Entity e, Set<UUID> present) {
		String name = e instanceof Player ? e.getName().getString()
			: (e.hasCustomName() && e.getCustomName() != null ? e.getCustomName().getString() : "");
		String extra = "";
		String mainHand = "";
		int flags = 0;
		float bodyYaw = e.getYRot();
		if (e instanceof MeiwakuNpc npc) {
			extra = npc.role().name();
			if (npc.isSitting()) flags |= Recording.FLAG_SITTING;
		} else if (e instanceof ItemEntity ie) {
			extra = BuiltInRegistries.ITEM.getKey(ie.getItem().getItem()).toString();
		} else if (e instanceof FallingBlockEntity fb) {
			extra = BlockStateParser.serialize(fb.getBlockState());
		}
		if (e instanceof LivingEntity le) {
			bodyYaw = le.yBodyRot;
			ItemStack held = le.getMainHandItem();
			if (!held.isEmpty()) mainHand = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
			if (le.swinging) flags |= Recording.FLAG_SWING;
			if (le.hurtTime > 0) flags |= Recording.FLAG_HURT;
			if (le.isSleeping()) flags |= Recording.FLAG_SLEEPING;
			if (le.isDeadOrDying()) flags |= Recording.FLAG_FALLEN;
		}
		if (e.isCrouching()) flags |= Recording.FLAG_SNEAK;
		if (e.isSprinting()) flags |= Recording.FLAG_SPRINT;
		if (e.isOnFire()) flags |= Recording.FLAG_FIRE;
		if (e.hasPose(Pose.SITTING)) flags |= Recording.FLAG_SITTING;
		if (e.hasPose(Pose.SWIMMING) && !e.isInWater()) flags |= Recording.FLAG_CRAWL;
		Entity vehicle = e.getVehicle();
		int vehicleKey = vehicle != null && present.contains(vehicle.getUUID()) ? keyOf(vehicle) : -1;
		return new Recording.EntitySnap(keyOf(e), typeId(e), name, extra, e.getX(), e.getY(), e.getZ(),
			e.getYRot(), e.getXRot(), e.getYHeadRot(), bodyYaw, flags, mainHand, vehicleKey);
	}
}
