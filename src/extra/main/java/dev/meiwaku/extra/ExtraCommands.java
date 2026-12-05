package dev.meiwaku.extra;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.meiwaku.extra.service.DisguiseService;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** /meiwaku extra answer <1〜3>（なりすまし中の客の質問にチャットのクリックで答える。誰でも使える）。 */
final class ExtraCommands {
	static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext ctx, Commands.CommandSelection sel) {
		dispatcher.register(Commands.literal("meiwaku")
			.then(Commands.literal("extra")
				.then(Commands.literal("answer")
					.then(Commands.argument("choice", IntegerArgumentType.integer(1, 3))
						.executes(c -> DisguiseService.answer(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "choice")))))));
	}

	private ExtraCommands() {}
}
