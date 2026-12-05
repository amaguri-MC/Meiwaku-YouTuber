package dev.meiwaku.props.service;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.block.CashRegisterBlock;
import dev.meiwaku.props.block.FurnitureBlock;
import dev.meiwaku.props.block.ProductShelfBlock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** props 全体のイベント配線: 毎tick処理・拡声器（チャット）・家具を壊す・ベッドで連続ジャンプ。 */
public final class PropsEvents {
	private static final int MEGAPHONE_WINDOW = 20 * 60;
	private static final double MEGAPHONE_RANGE = 48.0;
	private static final int BED_JUMPS = 3;
	private static final int BED_WINDOW = 20 * 10;

	private static final Map<UUID, Integer> MEGAPHONE = new HashMap<>();
	private static final Map<UUID, int[]> BED = new HashMap<>();       // [着地数, 最初の着地tick]
	private static final Map<UUID, Boolean> WAS_GROUND = new HashMap<>();
	private static final Map<UUID, Integer> AIR_TICKS = new HashMap<>();

	public static void armMegaphone(ServerPlayer p, int tick) {
		MEGAPHONE.put(p.getUUID(), tick);
	}

	public static void register() {
		SeatService.registerEvents();
		ServerTickEvents.END_SERVER_TICK.register(PropsEvents::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			PaintService.restoreAll();
			PropsTicker.clear();
			ColaService.clear();
			MEGAPHONE.clear(); BED.clear(); WAS_GROUND.clear(); AIR_TICKS.clear();
		});
		ServerMessageEvents.CHAT_MESSAGE.register((msg, sender, bound) -> onChat(msg, sender));
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (!(level instanceof ServerLevel sl)) return;
			Block b = state.getBlock();
			if (b instanceof FurnitureBlock || b instanceof CashRegisterBlock || b instanceof ProductShelfBlock) {
				Fx.prank(sl, PrankType.FURNITURE_BREAK, Vec3.atCenterOf(pos), player.getUUID(), null, 1.0F, b.getName().getString());
			}
		});
	}

	private static void tick(MinecraftServer server) {
		PropsTicker.tick(server);
		ColaService.tick(server);
		PaintService.tick(server);
		bedJump(server);
	}

	// ---------------------------------------------------------------- 拡声器
	private static void onChat(PlayerChatMessage msg, ServerPlayer sender) {
		Integer armed = MEGAPHONE.remove(sender.getUUID());
		if (armed == null) return;
		ServerLevel level = sender.level();
		if (level.getServer().getTickCount() - armed > MEGAPHONE_WINDOW) return;
		String text = msg.signedContent();
		if (text.length() > 40) text = text.substring(0, 40) + "…";
		Component title = Component.literal(text).withStyle(ChatFormatting.BOLD).withStyle(ChatFormatting.YELLOW);
		Component sub = Component.literal(sender.getName().getString() + " が叫んだ！").withStyle(ChatFormatting.WHITE);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(sender) > MEGAPHONE_RANGE * MEGAPHONE_RANGE) continue;
			p.connection.send(new ClientboundSetTitlesAnimationPacket(3, 60, 12));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
		Fx.sound(level, sender.position(), ModSounds.MEGAPHONE, 2.5F, 0.9F);
		Fx.prank(level, PrankType.MEGAPHONE, sender.position(), sender.getUUID(), null, 1.0F, text);
	}

	// ---------------------------------------------------------------- ベッドで連続ジャンプ
	private static void bedJump(MinecraftServer server) {
		int now = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			UUID id = p.getUUID();
			boolean on = p.onGround();
			Boolean was = WAS_GROUND.put(id, on);
			int air = AIR_TICKS.getOrDefault(id, 0);
			if (!on) { AIR_TICKS.put(id, air + 1); continue; }
			AIR_TICKS.put(id, 0);
			if (was == null || was || air < 5) continue; // 着地の瞬間（ある程度の滞空後）だけ数える
			BlockState below = p.getBlockStateOn();
			if (!below.is(BlockTags.BEDS)) { BED.remove(id); continue; }
			int[] rec = BED.get(id);
			if (rec == null || now - rec[1] > BED_WINDOW) { rec = new int[] {0, now}; BED.put(id, rec); }
			if (++rec[0] >= BED_JUMPS) {
				BED.remove(id);
				Fx.prank(p.level(), PrankType.FURNITURE_JUMP, p.position(), id, null, 1.0F, "ベッド");
			}
		}
	}

	private PropsEvents() {}
}
