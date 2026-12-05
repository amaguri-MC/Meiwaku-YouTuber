package dev.meiwaku.channel;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.meiwaku.channel.net.ChannelPayloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** channel 担当の入口: アップロードPC・スマホ・チャンネル・ショップ。 */
public class ChannelMod implements ModInitializer {
	@Override
	public void onInitialize() {
		ChannelRegistry.init();

		// 通信
		PayloadTypeRegistry.clientboundPlay().register(ChannelPayloads.State.TYPE, ChannelPayloads.State.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChannelPayloads.Comments.TYPE, ChannelPayloads.Comments.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChannelPayloads.Telop.TYPE, ChannelPayloads.Telop.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChannelPayloads.Celebrate.TYPE, ChannelPayloads.Celebrate.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChannelPayloads.Action.TYPE, ChannelPayloads.Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChannelPayloads.Action.TYPE,
			(payload, context) -> ChannelService.onAction(context.player(), payload));

		// 再生数の伸び・炎上度の減衰・停止解除（1 秒ごと）
		ServerTickEvents.END_SERVER_TICK.register(ChannelService::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ChannelService.onDisconnect(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ChannelService.onServerStopped());

		// デバッグ: /meiwaku channel money <数> | reset | stats （OP）
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
			Commands.literal("meiwaku")
				// /meiwaku start: 誰でも自分に使える。チャンネル初期化 + カメラとSDカードだけ持ってサバイバルで開始
				.then(Commands.literal("start").executes(ctx -> {
					ChannelService.start(ctx.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("channel")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("money").then(Commands.argument("amount", IntegerArgumentType.integer()).executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					int amount = IntegerArgumentType.getInteger(ctx, "amount");
					ChannelService.addMoney(p, amount);
					ctx.getSource().sendSuccess(() -> Component.literal("所持金を " + amount + "円 増やした"), true);
					return 1;
				})))
				.then(Commands.literal("reset").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					ChannelService.reset(p);
					ctx.getSource().sendSuccess(() -> Component.literal("チャンネルをリセットした"), true);
					return 1;
				}))
				.then(Commands.literal("stats").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					String text = ChannelService.stats(p);
					ctx.getSource().sendSuccess(() -> Component.literal(text), false);
					return 1;
				})))));
	}
}
