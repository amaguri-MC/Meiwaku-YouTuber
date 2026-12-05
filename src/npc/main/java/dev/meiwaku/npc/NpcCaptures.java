package dev.meiwaku.npc;

import dev.meiwaku.core.api.MapApi;
import dev.meiwaku.core.prank.PrankType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 警備員に確保されたプレイヤーの状態。確保 → 2秒の演出（動けない）→ 出口へテレポート → すぐ自由。
 * どの経路でも最大5秒で必ず解放する（時間切れ・ログアウト・死亡・ディメンション移動）。
 * 解放後10秒は警備員・店員が追わない（出口が同じエリア扱いでも確保の無限ループにならない）。
 * サーバースレッド専用・保存しない。
 */
final class NpcCaptures {
	static final int PERFORM_TICKS = 40;   // 2秒の演出
	static final int MAX_TICKS = 100;      // 5秒で必ず解放
	static final int GRACE_TICKS = 200;    // 解放後10秒は追わない

	private static final class Cap {
		long start;
		Identifier dim;
		String key;
		Vec3 guardPos;
	}

	private static final Map<UUID, Cap> CAPS = new HashMap<>();
	private static final Map<UUID, Long> GRACE = new HashMap<>();

	static boolean isCaptured(UUID p) { return CAPS.containsKey(p); }

	/** 確保中、または解放後10秒以内（警備員・店員が追ってはいけない）。 */
	static boolean isProtected(ServerLevel level, UUID p) {
		if (CAPS.containsKey(p)) return true;
		Long g = GRACE.get(p);
		if (g == null) return false;
		if (level.getGameTime() >= g) { GRACE.remove(p); return false; }
		return true;
	}

	/** 確保開始。すでに確保中なら false。 */
	static boolean begin(ServerLevel level, Player p, NpcEntity guard) {
		if (CAPS.containsKey(p.getUUID())) return false;
		Cap c = new Cap();
		c.start = level.getGameTime();
		c.dim = level.dimension().identifier();
		c.key = NpcBans.areaKey(level, guard.blockPosition());
		c.guardPos = guard.position();
		CAPS.put(p.getUUID(), c);
		NpcBans.ban(level, p.getUUID(), c.key); // 出禁30秒（すでに出禁中なら延長しない）
		if (p.isPassenger()) p.stopRiding();
		p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PERFORM_TICKS + 5, 6)); // 演出の間は動けない（効果は自然に切れる）
		if (p instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("警備員に確保された！"), true);
		return true;
	}

	static void tick(MinecraftServer server) {
		if (CAPS.isEmpty()) return;
		for (UUID id : new ArrayList<>(CAPS.keySet())) {
			Cap c = CAPS.get(id);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null || !p.isAlive() || !(p.level() instanceof ServerLevel level)) { CAPS.remove(id); continue; } // ログアウト・死亡
			if (!level.dimension().identifier().equals(c.dim)) { release(level, p); continue; }               // ディメンション移動
			long elapsed = level.getGameTime() - c.start;
			if (elapsed >= PERFORM_TICKS && elapsed < MAX_TICKS) {
				try {
					Vec3 exit = exitFor(level, p.position(), c.guardPos, c.key);
					if (p.isPassenger()) p.stopRiding();
					p.teleportTo(level, exit.x, exit.y, exit.z, Set.of(), p.getYRot(), p.getXRot(), true);
					p.sendSystemMessage(Component.literal("警備員につまみ出された！ このエリアは30秒間出禁です"), true);
				} catch (RuntimeException e) {
					dev.meiwaku.core.Meiwaku.LOG.warn("npc: escort teleport failed", e);
				}
				release(level, p);
			} else if (elapsed >= MAX_TICKS) {
				release(level, p); // 保険: 何があっても5秒で解放
			}
		}
	}

	private static void release(ServerLevel level, Player p) {
		CAPS.remove(p.getUUID());
		p.removeEffect(MobEffects.SLOWNESS);
		GRACE.put(p.getUUID(), level.getGameTime() + GRACE_TICKS);
	}

	/** つまみ出し先: MapApi.exitPoint（出禁エリアの外なら）、無ければ警備員の反対側へ20ブロック以上離れた、エリア外の立てる場所。 */
	static Vec3 exitFor(ServerLevel level, Vec3 playerPos, Vec3 guardPos, String bannedKey) {
		BlockPos pp = BlockPos.containing(playerPos);
		MapApi api = MapApi.get();
		Vec3 mapExit = null;
		if (api != null) {
			Optional<Vec3> e = api.exitPoint(level, pp);
			if (e.isEmpty()) e = api.exitPoint(level, BlockPos.containing(guardPos));
			if (e.isPresent()) {
				mapExit = e.get();
				if (!NpcBans.areaKey(level, BlockPos.containing(mapExit)).equals(bannedKey)) return mapExit;
			}
		}
		Vec3 dir = playerPos.subtract(guardPos);
		dir = new Vec3(dir.x, 0, dir.z);
		if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(1, 0, 0);
		dir = dir.normalize();
		double[] angles = {0, 0.6, -0.6, 1.2, -1.2, 2.0, -2.0, Math.PI};
		double[] dists = {20, 28, 40, 56, 72};
		Vec3 firstOk = null;
		for (double dist : dists) {
			for (double a : angles) {
				double cos = Math.cos(a), sin = Math.sin(a);
				double dx = dir.x * cos - dir.z * sin;
				double dz = dir.x * sin + dir.z * cos;
				BlockPos probe = BlockPos.containing(playerPos.x + dx * dist, playerPos.y, playerPos.z + dz * dist);
				if (!level.isLoaded(probe)) continue;
				BlockPos ok = NpcWorld.findStandable(level, probe, 5, 8);
				if (ok == null) continue;
				Vec3 v = Vec3.atBottomCenterOf(ok);
				if (firstOk == null) firstOk = v;
				if (!NpcBans.areaKey(level, ok).equals(bannedKey)) return v; // 出禁エリアの外
			}
		}
		if (mapExit != null) return mapExit;
		if (firstOk != null) return firstOk;
		return new Vec3(playerPos.x + dir.x * 20, playerPos.y, playerPos.z + dir.z * 20);
	}

	static void fireCaught(NpcEntity guard, Player p) {
		guard.fireType(PrankType.SECURITY_CAUGHT, p, guard);
	}

	private NpcCaptures() {}
}
