package dev.meiwaku.extra.service;

import dev.meiwaku.core.PlayerStatus;
import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraItems;
import dev.meiwaku.extra.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/**
 * 段ボール潜入。頭に段ボール箱をかぶって静止している間は PlayerStatus の hidden（NPC に見つからない）。動くと解除。
 * NPC の目の前（3 ブロック以内）で動くと見つかる（CARDBOARD_FOUND＋NPC がびっくり）。
 */
public final class CardboardService {
	private static final int STILL_TICKS = 10;
	private static final int SNEAK_COOLDOWN = 20 * 60;
	private static final int FOUND_COOLDOWN = 20 * 5;
	private static final double FOUND_RANGE = 3.0;

	private static final class State {
		Vec3 last;
		int still;
		long lastFound = -1000000L;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Long> LAST_SNEAK = new HashMap<>();

	static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			UUID id = p.getUUID();
			boolean wearing = p.getItemBySlot(EquipmentSlot.HEAD).is(ExtraItems.CARDBOARD_BOX);
			if (!wearing) {
				if (STATES.remove(id) != null) PlayerStatus.setHidden(id, false);
				continue;
			}
			State st = STATES.get(id);
			Vec3 pos = p.position();
			if (st == null) {
				st = new State();
				st.last = pos;
				STATES.put(id, st);
				Long last = LAST_SNEAK.get(id);
				if (last == null || now - last >= SNEAK_COOLDOWN) {
					LAST_SNEAK.put(id, now);
					p.sendSystemMessage(Component.translatable("meiwaku.extra.cardboard.on"), true);
					Fx.prank(p.level(), PrankType.CARDBOARD_SNEAK, pos, id, null, 1.0F, "段ボール");
				}
			}
			double dx = pos.x - st.last.x, dz = pos.z - st.last.z, dy = pos.y - st.last.y;
			boolean moved = dx * dx + dz * dz > 0.0004 || Math.abs(dy) > 0.12;
			st.last = pos;
			if (moved) {
				st.still = 0;
				PlayerStatus.setHidden(id, false);
				checkFound(p, st, now);
			} else if (++st.still >= STILL_TICKS) {
				PlayerStatus.setHidden(id, true);
			}
		}
	}

	/** 動いた段ボールが NPC の目の前なら見つかる。 */
	private static void checkFound(ServerPlayer p, State st, long now) {
		if (now - st.lastFound < FOUND_COOLDOWN) return;
		ServerLevel level = p.level();
		Vec3 pos = p.position();
		for (Entity e : Npcs.near(level, pos, FOUND_RANGE, null)) {
			Vec3 to = pos.subtract(e.position());
			double len = Math.sqrt(to.x * to.x + to.z * to.z);
			if (len > 1.0E-4) {
				Vec3 look = e.getLookAngle();
				double dot = (look.x * to.x + look.z * to.z) / len;
				if (dot < 0.0) continue; // 背中側（目の前ではない）
			}
			st.lastFound = now;
			Component title = Component.translatable("meiwaku.extra.cardboard.found").withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
			for (ServerPlayer q : level.players()) {
				if (q.distanceToSqr(p) > 16.0 * 16.0) continue;
				q.connection.send(new ClientboundSetTitlesAnimationPacket(2, 30, 8));
				q.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("")));
				q.connection.send(new ClientboundSetTitleTextPacket(title));
			}
			((MeiwakuNpc) e).react(Reaction.STARTLED, p);
			Fx.prank(level, PrankType.CARDBOARD_FOUND, e.position(), p.getUUID(), e, 1.0F, "段ボール");
			return;
		}
	}

	static void onDisconnect(ServerPlayer p) {
		STATES.remove(p.getUUID());
		PlayerStatus.setHidden(p.getUUID(), false);
	}

	static void clear() { STATES.clear(); LAST_SNEAK.clear(); }

	private CardboardService() {}
}
