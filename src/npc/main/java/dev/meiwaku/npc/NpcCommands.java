package dev.meiwaku.npc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.meiwaku.core.npc.NpcRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** /meiwaku npc <role>（目の前に1体）、/meiwaku car（目の前に、前方へ直進する2点 lane の車）。 */
final class NpcCommands {
	static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext ctx, Commands.CommandSelection sel) {
		LiteralArgumentBuilder<CommandSourceStack> npc = Commands.literal("npc");
		for (NpcRole role : NpcRole.values()) {
			npc.then(Commands.literal(role.name().toLowerCase(Locale.ROOT)).executes(c -> spawnNpc(c.getSource(), role)));
		}
		LiteralArgumentBuilder<CommandSourceStack> sec = Commands.literal("security");
		for (NpcSettings.Security m : NpcSettings.Security.values()) {
			sec.then(Commands.literal(m.name().toLowerCase(Locale.ROOT)).executes(c -> setSecurity(c.getSource(), m)));
		}
		npc.then(sec);
		dispatcher.register(Commands.literal("meiwaku")
			.then(npc)
			.then(Commands.literal("car").executes(c -> spawnCar(c.getSource()))));
	}

	private static int setSecurity(CommandSourceStack src, NpcSettings.Security m) {
		NpcSettings.get(src.getServer()).setSecurity(m);
		String text = switch (m) {
			case NORMAL -> "警備員: 通常";
			case WEAK -> "警備員: 弱め（店員は警備員を呼べない・追跡10秒）";
			case OFF -> "警備員: 無効（反応しない）";
		};
		src.sendSuccess(() -> Component.literal(text), true);
		return 1;
	}

	private static int spawnNpc(CommandSourceStack src, NpcRole role) throws CommandSyntaxException {
		ServerPlayer p = src.getPlayerOrException();
		ServerLevel level = src.getLevel();
		Direction d = p.getDirection();
		BlockPos at = p.blockPosition().relative(d, 2);
		BlockPos stand = NpcWorld.findStandable(level, at, 2, 3);
		if (stand == null) stand = at;
		Entity e = new NpcApiImpl().spawnNpc(level, stand, role, 12);
		if (e == null) {
			src.sendFailure(Component.literal("NPCを出せませんでした"));
			return 0;
		}
		src.sendSuccess(() -> Component.literal(role.label + "を出しました"), false);
		return 1;
	}

	private static int spawnCar(CommandSourceStack src) throws CommandSyntaxException {
		ServerPlayer p = src.getPlayerOrException();
		ServerLevel level = src.getLevel();
		Direction d = p.getDirection();
		BlockPos start = p.blockPosition().relative(d, 4);
		BlockPos end0 = start.relative(d, 60);
		BlockPos end = level.isLoaded(end0) ? NpcWorld.findStandable(level, end0, 6, 8) : null;
		if (end == null) end = end0;
		List<BlockPos> lane = new ArrayList<>();
		lane.add(start);
		lane.add(end);
		Entity e = new NpcApiImpl().spawnCar(level, lane, ThreadLocalRandom.current().nextInt(8));
		if (e == null) {
			src.sendFailure(Component.literal("車を出せませんでした"));
			return 0;
		}
		src.sendSuccess(() -> Component.literal("車を出しました（前方へ直進します）"), false);
		return 1;
	}

	private NpcCommands() {}
}
