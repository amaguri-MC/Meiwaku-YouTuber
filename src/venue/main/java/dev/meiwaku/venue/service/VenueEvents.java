package dev.meiwaku.venue.service;

import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.block.AutoDoorBlock;
import dev.meiwaku.venue.block.CallButtonBlock;
import dev.meiwaku.venue.block.FountainCoreBlock;
import dev.meiwaku.venue.block.MedalPusherBlock;
import dev.meiwaku.venue.block.PunchingMachineBlock;
import dev.meiwaku.venue.block.Punchable;
import dev.meiwaku.venue.block.TicketGateBlock;
import dev.meiwaku.venue.entity.TrainEntity;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** venue 全体のイベント配線: 毎tick・チャット・殴る・電車内の迷惑行為（TRAIN_RIDE）・一時文字の掃除。 */
public final class VenueEvents {
	private static final Cooldown<UUID> TRAIN_CD = new Cooldown<>(100);

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(VenueEvents::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearAll());
		ServerMessageEvents.CHAT_MESSAGE.register((msg, sender, bound) -> NoiseHub.onChat(sender));
		// 殴ると何か起きるブロック。クライアントは PASS（FAIL にするとサーバーに届かない）。サーバーで処理し、クリエイティブでは壊れないよう FAIL。
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp) || sp.isSpectator()) return InteractionResult.PASS;
			BlockState st = sl.getBlockState(pos);
			if (!(st.getBlock() instanceof Punchable p)) return InteractionResult.PASS;
			p.onPunch(sl, pos, st, sp);
			return sp.getAbilities().instabuild && !sp.isShiftKeyDown() ? InteractionResult.FAIL : InteractionResult.PASS;
		});
		// 前回の一時文字（ArmorStand）が残っていたら消す
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity.entityTags().contains(PopText.TAG)) entity.discard();
		});
		// 電車の中で迷惑行為をしたら TRAIN_RIDE も出す
		PrankEvents.register(VenueEvents::onPrank);
	}

	private static void tick(MinecraftServer server) {
		NoiseHub.tick(server);
		CallService.tick(server);
		PopText.tick(server);
	}

	private static void onPrank(PrankEvent e) {
		if (e.type() == PrankType.TRAIN_RIDE || e.type().reaction || e.actor() == null) return;
		ServerPlayer p = e.level().getServer().getPlayerList().getPlayer(e.actor());
		if (p == null || p.level() != e.level()) return;
		AABB near = p.getBoundingBox().inflate(24.0, 8.0, 24.0);
		for (TrainEntity t : e.level().getEntitiesOfClass(TrainEntity.class, near)) {
			if (!t.carries(p)) continue;
			if (!TRAIN_CD.tryUse(p.getUUID(), e.level().getServer().getTickCount())) return;
			Fx.prank(e.level(), PrankType.TRAIN_RIDE, p.position(), p.getUUID(), e.victim(), e.intensity(), e.type().name());
			return;
		}
	}

	private static void clearAll() {
		NoiseHub.clear();
		CallService.clear();
		PopText.clear();
		GymService.clear();
		AutoDoorBlock.clear();
		CallButtonBlock.clear();
		FountainCoreBlock.clear();
		MedalPusherBlock.clear();
		PunchingMachineBlock.clear();
		TicketGateBlock.clear();
		TRAIN_CD.clear();
		TrainEntity.clearHeld();
	}

	private VenueEvents() {}
}
