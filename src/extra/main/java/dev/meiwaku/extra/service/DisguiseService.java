package dev.meiwaku.extra.service;

import dev.meiwaku.core.PlayerStatus;
import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraItems;
import dev.meiwaku.extra.Fx;
import dev.meiwaku.extra.logic.CustomerQuiz;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 店員になりすまし。制服（胸装備）を着ると PlayerStatus の disguise が "CLERK" になり、外すと解除。
 * なりすまし中に迷惑行為（reaction==false の PrankEvent）をすると「偽店員だ！」でバレる。
 * なりすまし中に買い物客を右クリックすると質問され、チャットの選択肢で答えると反応が返る。
 */
public final class DisguiseService {
	public static final String ROLE = "CLERK";
	private static final int DISGUISE_COOLDOWN = 20 * 60;
	private static final double BUST_RANGE = 24.0;
	private static final int QUESTION_TTL = 20 * 30;

	private record Pending(UUID npc, CustomerQuiz.Question question, long expire) {}

	private static final Set<UUID> WORN = new HashSet<>();
	private static final Set<UUID> BUSTED = new HashSet<>();
	private static final Map<UUID, Long> LAST_DISGUISE = new HashMap<>();
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	// ---------------------------------------------------------------- 着る・脱ぐ
	static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			UUID id = p.getUUID();
			boolean wearing = p.getItemBySlot(EquipmentSlot.CHEST).is(ExtraItems.STAFF_UNIFORM);
			boolean was = WORN.contains(id);
			if (wearing && !was) {
				WORN.add(id);
				BUSTED.remove(id);
				PlayerStatus.setDisguise(id, ROLE);
				Long last = LAST_DISGUISE.get(id);
				if (last == null || now - last >= DISGUISE_COOLDOWN) {
					LAST_DISGUISE.put(id, now);
					p.sendSystemMessage(Component.translatable("meiwaku.extra.disguise.on"), true);
					Fx.prank(p.level(), PrankType.DISGUISE, p.position(), id, null, 1.0F, "店員");
				}
			} else if (!wearing && was) {
				WORN.remove(id);
				BUSTED.remove(id);
				if (ROLE.equals(PlayerStatus.disguise(id))) PlayerStatus.setDisguise(id, null);
			}
		}
		PENDING.values().removeIf(pd -> now > pd.expire);
	}

	// ---------------------------------------------------------------- バレる
	/** PrankEvents の購読: なりすまし中の迷惑行為は偽店員バレ。 */
	public static void onPrank(PrankEvent e) {
		if (e.actor() == null || e.type().reaction || e.type() == PrankType.DISGUISE) return;
		if (!ROLE.equals(PlayerStatus.disguise(e.actor()))) return;
		ServerPlayer actor = e.level().getServer().getPlayerList().getPlayer(e.actor());
		if (actor == null) return;
		PlayerStatus.setDisguise(e.actor(), null);
		BUSTED.add(e.actor());

		Component title = Component.translatable("meiwaku.extra.disguise.busted").withStyle(ChatFormatting.BOLD, ChatFormatting.RED);
		Component sub = Component.literal(actor.getName().getString() + " のなりすましがバレた！").withStyle(ChatFormatting.WHITE);
		for (ServerPlayer p : e.level().players()) {
			if (p.distanceToSqr(actor) > BUST_RANGE * BUST_RANGE) continue;
			p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 36, 8));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
		for (Entity n : Npcs.near(e.level(), actor.position(), BUST_RANGE, m -> Npcs.isStaff(m.role()))) {
			((MeiwakuNpc) n).react(Reaction.CHASE, actor);
		}
		Fx.prank(e.level(), PrankType.DISGUISE_BUSTED, actor.position(), e.actor(), null, 1.0F, e.type().label);
	}

	// ---------------------------------------------------------------- 客の質問
	/** 右クリックの割り込み（UseEntityCallback）。なりすまし中に買い物客へ。 */
	public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand, Entity target) {
		if (level.isClientSide() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer sp) || !(target instanceof MeiwakuNpc npc)) return InteractionResult.PASS;
		if (npc.role() != NpcRole.SHOPPER || !ROLE.equals(PlayerStatus.disguise(sp.getUUID()))) return InteractionResult.PASS;
		ask(sp, target);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void ask(ServerPlayer p, Entity npc) {
		long now = p.level().getServer().getTickCount();
		CustomerQuiz.Question q = CustomerQuiz.pick(java.util.concurrent.ThreadLocalRandom.current());
		PENDING.put(p.getUUID(), new Pending(npc.getUUID(), q, now + QUESTION_TTL));
		p.sendSystemMessage(Component.literal("【お客さん】「" + q.text() + "」").withStyle(ChatFormatting.YELLOW));
		for (int i = 0; i < q.options().size(); i++) {
			Style style = Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand("/meiwaku extra answer " + (i + 1)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("クリックでこう答える")));
			p.sendSystemMessage(Component.literal("  [" + (i + 1) + "] " + q.options().get(i).text()).withStyle(style));
		}
	}

	/** /meiwaku extra answer <1..3> */
	public static int answer(ServerPlayer p, int choice) {
		Pending pd = PENDING.remove(p.getUUID());
		long now = p.level().getServer().getTickCount();
		if (pd == null || now > pd.expire) {
			p.sendSystemMessage(Component.translatable("meiwaku.extra.quiz.none"));
			return 0;
		}
		List<CustomerQuiz.Option> opts = pd.question.options();
		if (choice < 1 || choice > opts.size()) return 0;
		CustomerQuiz.Option opt = opts.get(choice - 1);
		ServerLevel level = p.level();
		Entity e = level.getEntity(pd.npc);
		ChatFormatting color = switch (opt.outcome()) {
			case THANKS -> ChatFormatting.GREEN;
			case CONFUSED -> ChatFormatting.GOLD;
			case ANGRY -> ChatFormatting.RED;
		};
		p.sendSystemMessage(Component.literal("【お客さん】「" + opt.reply() + "」").withStyle(color));
		if (e instanceof MeiwakuNpc npc && e.isAlive()) {
			Vec3 head = e.position().add(0.0, e.getBbHeight() + 0.2, 0.0);
			switch (opt.outcome()) {
				case THANKS -> Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, head, 8, 0.3, 0.2, 0.3, 0.0);
				case CONFUSED -> npc.react(Reaction.EMBARRASSED, p);
				case ANGRY -> npc.react(Reaction.ANGRY, p);
			}
		}
		return 1;
	}

	static void clear() {
		WORN.clear(); BUSTED.clear(); LAST_DISGUISE.clear(); PENDING.clear();
	}

	private DisguiseService() {}
}
