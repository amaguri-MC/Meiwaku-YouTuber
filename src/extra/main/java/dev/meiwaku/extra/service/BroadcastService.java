package dev.meiwaku.extra.service;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 館内放送ジャック。放送卓を右クリック（マイク所持）で 30 秒間「放送中」になり、その間のチャットが
 * 「ピンポンパンポーン♪」の後、同じマップ（マップ外なら半径 64）の全員の画面に大きなテロップ（タイトル表示）で流れる。
 */
public final class BroadcastService {
	public static final int DURATION_TICKS = 20 * 30;
	private static final double FALLBACK_RANGE = 64.0;
	private static final int CHIME_DELAY = 52;      // チャイムが鳴り終わってからテロップ
	private static final int PAGE_CHARS = 13;       // タイトル 1 画面の文字数（4 倍拡大でも収まる）
	private static final int MAX_PAGES = 4;
	private static final int PAGE_TICKS = 44;

	private record Session(long endTick, BlockPos console) {}

	private static final Map<UUID, Session> ACTIVE = new HashMap<>();

	public static boolean isOn(ServerPlayer p) {
		return ACTIVE.containsKey(p.getUUID());
	}

	/** 放送卓をマイクで使った。 */
	public static void start(ServerPlayer p, ServerLevel level, BlockPos console) {
		MinecraftServer server = level.getServer();
		long now = server.getTickCount();
		ACTIVE.put(p.getUUID(), new Session(now + DURATION_TICKS, console.immutable()));
		Vec3 at = Vec3.atCenterOf(console);
		Fx.sound(level, at, ExtraSounds.MIC_ON, 1.0F, 1.0F);
		p.sendSystemMessage(Component.translatable("meiwaku.extra.pa.on"), true);

		Optional<String> map = Npcs.mapAt(level, console);
		String where = map.orElse("館内");
		Fx.prank(level, PrankType.BROADCAST_JACK, at, p.getUUID(), null, 1.0F, where);

		// 店員・警備員は声の主を追いかける（驚く方は npc 担当が BROADCAST_JACK を聞いて反応する）
		for (Entity e : Npcs.near(level, at, FALLBACK_RANGE, n -> Npcs.isStaff(n.role()))) {
			if (!Npcs.sameArea(level, console, map, e.position(), FALLBACK_RANGE)) continue;
			((MeiwakuNpc) e).react(Reaction.CHASE, p);
		}
	}

	/** チャットが来た。放送中なら館内に流す。 */
	public static void onChat(PlayerChatMessage msg, ServerPlayer sender) {
		Session s = ACTIVE.get(sender.getUUID());
		if (s == null) return;
		ServerLevel level = sender.level();
		MinecraftServer server = level.getServer();
		if (server.getTickCount() > s.endTick) { ACTIVE.remove(sender.getUUID()); return; }
		String text = msg.signedContent().strip();
		if (text.isEmpty()) return;

		Optional<String> map = Npcs.mapAt(level, s.console);
		List<UUID> targets = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (Npcs.sameArea(level, s.console, map, p.position(), FALLBACK_RANGE)) targets.add(p.getUUID());
		}
		for (UUID id : targets) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) Fx.soundTo(p, ExtraSounds.PA_CHIME, 1.0F, 1.0F);
		}
		List<String> pages = paginate(text);
		String name = sender.getName().getString();
		for (int i = 0; i < pages.size(); i++) {
			String page = pages.get(i);
			Ticker.later(server, CHIME_DELAY + i * PAGE_TICKS, () -> showTelop(server, targets, page, name));
		}
	}

	/** 本文を 1 画面ぶんずつに切る（長すぎる分は … で打ち切り）。 */
	static List<String> paginate(String text) {
		List<String> out = new ArrayList<>();
		int i = 0;
		while (i < text.length() && out.size() < MAX_PAGES) {
			int end = Math.min(text.length(), i + PAGE_CHARS);
			String page = text.substring(i, end);
			i = end;
			if (out.size() == MAX_PAGES - 1 && i < text.length()) page += "…";
			out.add(page);
		}
		return out;
	}

	private static void showTelop(MinecraftServer server, List<UUID> targets, String page, String name) {
		Component title = Component.literal(page).withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW);
		Component sub = Component.literal("【館内放送】 " + name).withStyle(ChatFormatting.WHITE);
		for (UUID id : targets) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) continue;
			p.connection.send(new ClientboundSetTitlesAnimationPacket(2, PAGE_TICKS - 9, 7));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Map.Entry<UUID, Session>> it = ACTIVE.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Session> en = it.next();
			if (now <= en.getValue().endTick) continue;
			it.remove();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p != null) p.sendSystemMessage(Component.translatable("meiwaku.extra.pa.off"), true);
		}
	}

	static void clear() { ACTIVE.clear(); }

	private BroadcastService() {}
}
