package dev.meiwaku.camera;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.meiwaku.core.MeiwakuComponents;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** デバッグ用コマンド（OP）。/meiwaku camera sd = 手に持っている SD カードを空にする。 */
final class CameraCommands {
	static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
			Commands.literal("meiwaku").then(Commands.literal("camera")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("sd").executes(ctx -> clearSd(ctx.getSource()))))));
	}

	private static int clearSd(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer p = source.getPlayerOrException();
		ItemStack s = p.getMainHandItem();
		if (s.getItem() != CameraItems.SD_CARD) s = p.getOffhandItem();
		if (s.getItem() != CameraItems.SD_CARD) {
			source.sendFailure(Component.literal("SDカードを手に持ってね"));
			return 0;
		}
		s.set(MeiwakuComponents.USED_TICKS, 0);
		s.set(MeiwakuComponents.CLIPS, List.of());
		source.sendSuccess(() -> Component.literal("SDカードを空にした"), false);
		return 1;
	}

	private CameraCommands() {}
}
