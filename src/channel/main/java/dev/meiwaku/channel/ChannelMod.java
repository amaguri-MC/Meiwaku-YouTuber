package dev.meiwaku.channel;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.meiwaku.channel.net.ChannelPayloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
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

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ChannelService.onJoin(handler.getPlayer()));

		// /meiwaku start | start confirm / channel create | invite | join | leave | kick | info（誰でも）
		// /meiwaku channel money <数> | reset | stats（デバッグ。OP）
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
			Commands.literal("meiwaku")
				// 持ち物（カメラ・SD・スマホ）を持って開始。チャンネルが無ければ作る。オーナーが進捗ありで打つと確認が出る
				.then(Commands.literal("start")
					.executes(ctx -> {
						ChannelService.start(ctx.getSource().getPlayerOrException());
						return 1;
					})
					.then(Commands.literal("confirm").executes(ctx -> {
						ChannelService.startConfirmed(ctx.getSource().getPlayerOrException());
						return 1;
					})))
				.then(Commands.literal("channel")
				.then(Commands.literal("create").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
					ChannelMembership.create(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name"));
					return 1;
				})))
				.then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
					ChannelMembership.invite(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"));
					return 1;
				})))
				.then(Commands.literal("join").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
					ChannelMembership.join(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name"));
					return 1;
				})))
				.then(Commands.literal("leave").executes(ctx -> {
					ChannelMembership.leave(ctx.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("kick").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
					ChannelMembership.kick(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"));
					return 1;
				})))
				.then(Commands.literal("info").executes(ctx -> {
					ChannelMembership.info(ctx.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("money").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.argument("amount", IntegerArgumentType.integer()).executes(ctx -> {
						ServerPlayer p = ctx.getSource().getPlayerOrException();
						int amount = IntegerArgumentType.getInteger(ctx, "amount");
						ChannelService.addMoney(p, amount);
						ctx.getSource().sendSuccess(() -> Component.literal("チャンネルの所持金を " + amount + "円 増やした"), true);
						return 1;
					})))
				.then(Commands.literal("reset").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					ChannelService.reset(p);
					ctx.getSource().sendSuccess(() -> Component.literal("チャンネルをリセットした"), true);
					return 1;
				}))
				.then(Commands.literal("stats").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					String text = ChannelService.stats(p);
					ctx.getSource().sendSuccess(() -> Component.literal(text), false);
					return 1;
				})))));
	}
}
