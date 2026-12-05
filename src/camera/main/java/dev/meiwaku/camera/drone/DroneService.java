package dev.meiwaku.camera.drone;

import dev.meiwaku.camera.CameraItems;
import dev.meiwaku.camera.net.DroneInputPayload;
import dev.meiwaku.camera.net.DroneStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** ドローン操縦の管理（サーバースレッド専用）。操縦者の体はその場に残り、視点だけドローンに移る。 */
public final class DroneService {
	/** 操縦者 → 操縦中のドローン。 */
	private static final Map<UUID, DroneEntity> PILOTS = new HashMap<>();
	/** ドローンを探す範囲（置いた場所から離れすぎていたら操縦できない）。 */
	private static final double FIND_RANGE = 64.0;

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(DroneInputPayload.TYPE, DroneInputPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DroneStatePayload.TYPE, DroneStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DroneInputPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			DroneEntity d = PILOTS.get(p.getUUID());
			if (d == null) return;
			if (payload.exit()) stop(p);
			else d.setInput(payload.fwd(), payload.strafe(), payload.up(), payload.yaw(), payload.pitch());
		});
		ServerTickEvents.END_SERVER_TICK.register(DroneService::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> stop(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PILOTS.clear());
		// 操縦中に痛い目に遭ったら（体は無防備）操縦を解く
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0.0F && entity instanceof ServerPlayer p && PILOTS.containsKey(p.getUUID())) {
				p.sendOverlayMessage(Component.literal("ダメージで操縦が中断した！"));
				stop(p);
			}
		});
	}

	/** 操縦中のドローン（いなければ null）。録画のカメラ位置にも使う。 */
	public static DroneEntity droneOf(ServerPlayer p) { return PILOTS.get(p.getUUID()); }

	/** カメラの Shift+右クリック（または drone 実体への Shift+右クリック）。操縦中なら戻る。 */
	public static void toggle(ServerPlayer p, DroneEntity target) {
		if (PILOTS.containsKey(p.getUUID())) {
			stop(p);
			return;
		}
		DroneEntity d = target != null ? target : findOwned(p);
		if (d == null) {
			p.sendOverlayMessage(Component.literal("近くに自分のドローンが無い（地面に置いてね）"));
			return;
		}
		if (d.pilot() != null || d.isRemoved()) return;
		if (d.battery() < DroneMath.BATTERY_TICKS / 10) {
			p.sendOverlayMessage(Component.literal("ドローンの電池が足りない！充電中…"));
			return;
		}
		if (d.level() != p.level()) return;
		d.setPilot(p.getUUID());
		d.setInput(0, 0, 0, p.getYRot(), p.getXRot());
		PILOTS.put(p.getUUID(), d);
		sendState(p, d, true);
		p.sendOverlayMessage(Component.literal("ドローン操縦！ WASD+ジャンプ/しゃがみ。Shift+右クリックかESCで戻る"));
	}

	public static void stop(ServerPlayer p) {
		DroneEntity d = PILOTS.remove(p.getUUID());
		if (d == null) return;
		d.setPilot(null);
		if (!p.hasDisconnected()) ServerPlayNetworking.send(p, new DroneStatePayload(false, d.getId(), d.battery(), 0, 0));
	}

	/** 自分のドローンで空いているもののうち一番近いもの。 */
	private static DroneEntity findOwned(ServerPlayer p) {
		AABB box = p.getBoundingBox().inflate(FIND_RANGE);
		List<Entity> found = p.level().getEntities((Entity) null, box,
			e -> e instanceof DroneEntity d && !d.isRemoved() && d.pilot() == null && p.getUUID().equals(d.owner()));
		DroneEntity best = null;
		for (Entity e : found) {
			if (best == null || e.distanceToSqr(p) < best.distanceToSqr(p)) best = (DroneEntity) e;
		}
		return best;
	}

	private static boolean holdsCamera(ServerPlayer p) {
		return p.getMainHandItem().getItem() == CameraItems.CAMERA || p.getOffhandItem().getItem() == CameraItems.CAMERA;
	}

	private static void sendState(ServerPlayer p, DroneEntity d, boolean piloting) {
		ServerPlayNetworking.send(p, new DroneStatePayload(piloting, d.getId(), d.battery(),
			(int) Math.round(d.getY() - p.getY()), (int) Math.round(d.distanceTo(p))));
	}

	private static void tick(MinecraftServer server) {
		if (PILOTS.isEmpty()) return;
		for (UUID id : new ArrayList<>(PILOTS.keySet())) {
			DroneEntity d = PILOTS.get(id);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (d == null) continue;
			if (p == null || p.isRemoved() || !p.isAlive() || p.hasDisconnected() || d.isRemoved()
				|| d.level() != p.level() || !holdsCamera(p)) {
				if (p != null) stop(p);
				else { PILOTS.remove(id); d.setPilot(null); }
				continue;
			}
			if (d.tickCount % 5 == 0) sendState(p, d, true);
		}
	}

	private DroneService() {}
}
