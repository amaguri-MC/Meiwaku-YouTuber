package dev.meiwaku.replay.client;

import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.replay.PlaybackTimeline;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * ゴースト（録画の実体を再現するクライアント専用の実体）の管理。仮 ID は負の数。
 * 位置は END_CLIENT_TICK で毎 tick 上書きする（Level の tick が setOldPosAndRot を先に呼ぶので、描画は前 tick との間を補間する）。
 */
final class GhostManager {
	private static final class Ghost {
		Entity e;
		float lastBody, lastHead;
		boolean hurtPrev;
		double lastX, lastZ;
		String mainHand = "";
	}

	private final Map<Integer, Ghost> ghosts = new HashMap<>();
	private final Set<Integer> failed = new HashSet<>();
	private ClientLevel level;
	private int nextId = -1000;

	/** poses を反映する。レベルが替わっていたら（ディメンション移動）作り直す。 */
	void update(ClientLevel lv, List<PlaybackTimeline.GhostPose> poses) {
		if (lv != level) {
			ghosts.clear(); // 古いレベルごと実体は消えている
			failed.clear();
			level = lv;
		}
		Set<Integer> seen = new HashSet<>();
		for (PlaybackTimeline.GhostPose p : poses) {
			seen.add(p.key());
			Ghost g = ghosts.get(p.key());
			if (g == null) {
				if (failed.contains(p.key())) continue;
				g = spawn(lv, p);
				if (g == null) { failed.add(p.key()); continue; }
				ghosts.put(p.key(), g);
			}
			apply(g, p);
		}
		Iterator<Map.Entry<Integer, Ghost>> it = ghosts.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Ghost> en = it.next();
			if (!seen.contains(en.getKey())) {
				remove(lv, en.getValue());
				it.remove();
			}
		}
	}

	/** 全部消す。 */
	void clear() {
		if (level != null) {
			for (Ghost g : ghosts.values()) remove(level, g);
		}
		ghosts.clear();
		failed.clear();
	}

	private static void remove(ClientLevel lv, Ghost g) {
		try {
			lv.removeEntity(g.e.getId(), Entity.RemovalReason.DISCARDED);
		} catch (RuntimeException ignored) {
			// レベルが破棄済みなら何もしない
		}
	}

	private Ghost spawn(ClientLevel lv, PlaybackTimeline.GhostPose p) {
		Entity e = GhostFactory.create(lv, p.base());
		if (e == null) return null;
		e.setId(nextId--);
		e.setPos(p.x(), p.y(), p.z());
		e.setYRot(p.yaw());
		e.setXRot(p.pitch());
		e.setNoGravity(true);
		e.noPhysics = true;
		e.setSilent(true);
		if (e instanceof Mob m) m.setNoAi(true);
		Ghost g = new Ghost();
		g.e = e;
		g.lastX = p.x();
		g.lastZ = p.z();
		if (e instanceof LivingEntity l) {
			l.yBodyRot = p.bodyYaw();
			l.yBodyRotO = p.bodyYaw();
			l.yHeadRot = p.headYaw();
			l.yHeadRotO = p.headYaw();
			g.lastBody = p.bodyYaw();
			g.lastHead = p.headYaw();
		}
		e.setOldPosAndRot();
		lv.addEntity(e);
		return g;
	}

	private static void apply(Ghost g, PlaybackTimeline.GhostPose p) {
		Entity e = g.e;
		Recording.EntitySnap s = p.base();
		double dx = p.x() - g.lastX, dz = p.z() - g.lastZ;
		g.lastX = p.x();
		g.lastZ = p.z();
		e.setPos(p.x(), p.y(), p.z());
		e.setYRot(p.yaw());
		e.setXRot(p.pitch());
		e.setDeltaMovement(Vec3.ZERO);
		int f = s.flags();
		e.setSprinting((f & Recording.FLAG_SPRINT) != 0);
		e.setRemainingFireTicks((f & Recording.FLAG_FIRE) != 0 ? 40 : 0);
		if (!(e instanceof LivingEntity l)) return;

		// 歩行アニメ: Level の tick は位置を上書きする前に走るので差分が 0 になる。ここで位置の差分から更新する。
		float moved = (float) Math.sqrt(dx * dx + dz * dz);
		if (moved > 4f) moved = 0f; // 瞬間移動は歩きにしない
		l.walkAnimation.update(Math.min(moved * 4f, 1f), 0.8f, 1.0f);

		l.yBodyRotO = g.lastBody;
		l.yHeadRotO = g.lastHead;
		l.yBodyRot = p.bodyYaw();
		l.yHeadRot = p.headYaw();
		g.lastBody = p.bodyYaw();
		g.lastHead = p.headYaw();

		if ((f & Recording.FLAG_SWING) != 0 && !l.swinging) l.swing(InteractionHand.MAIN_HAND);
		boolean hurt = (f & Recording.FLAG_HURT) != 0;
		if (hurt && !g.hurtPrev) {
			l.hurtTime = 10;
			l.hurtDuration = 10;
		}
		g.hurtPrev = hurt;
		l.deathTime = (f & Recording.FLAG_FALLEN) != 0 ? 20 : 0;

		if (l instanceof Avatar) {
			Pose pose = (f & Recording.FLAG_SLEEPING) != 0 ? Pose.SLEEPING
				: (f & Recording.FLAG_CRAWL) != 0 ? Pose.SWIMMING
				: (f & Recording.FLAG_SNEAK) != 0 ? Pose.CROUCHING
				: Pose.STANDING;
			if (l.getPose() != pose) l.setPose(pose);
		} else {
			l.setShiftKeyDown((f & Recording.FLAG_SNEAK) != 0);
		}

		if (!s.mainHand().equals(g.mainHand)) {
			g.mainHand = s.mainHand();
			l.setItemSlot(EquipmentSlot.MAINHAND, stackOf(g.mainHand));
		}
	}

	private static ItemStack stackOf(String itemId) {
		if (itemId == null || itemId.isEmpty()) return ItemStack.EMPTY;
		Identifier id = Identifier.tryParse(itemId);
		if (id == null) return ItemStack.EMPTY;
		Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
		return item.isPresent() ? new ItemStack(item.get()) : ItemStack.EMPTY;
	}
}
