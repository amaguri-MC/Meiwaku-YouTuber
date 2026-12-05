package dev.meiwaku.maps;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.meiwaku.maps.data.MapData;
import java.io.IOException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /meiwaku map list | build &lt;mall|furniture|road|office|staffroom|convenience|family_restaurant|library|school|station|park|arcade|cinema|home&gt; | town （OP） */
final class MapsCommands {
	static final List<String> NAMES = List.of("mall", "furniture", "road", "office", "staffroom",
		"convenience", "family_restaurant", "library", "school", "station", "park", "arcade", "cinema", "home");

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> build = Commands.literal("build");
		for (String name : NAMES) {
			build.then(Commands.literal(name).executes(ctx -> start(ctx.getSource(), name)));
		}
		dispatcher.register(Commands.literal("meiwaku")
			.then(Commands.literal("map")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
				.then(build)
				.then(Commands.literal("town").executes(ctx -> start(ctx.getSource(), "town")))));
	}

	private static int start(CommandSourceStack src, String what) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = src.getPlayerOrException();
		try {
			MapBuilder.start(player, what);
			return 1;
		} catch (IllegalStateException e) {
			src.sendFailure(Component.translatable("meiwaku.maps.build.busy"));
		} catch (IOException e) {
			src.sendFailure(Component.translatable("meiwaku.maps.build.failed", String.valueOf(e.getMessage())));
		}
		return 0;
	}

	private static int list(CommandSourceStack src) {
		src.sendSuccess(() -> Component.translatable("meiwaku.maps.list.header"), false);
		MapStore store = MapStore.get(src.getServer());
		for (String name : NAMES) {
			String size = "?";
			try {
				MapData m = MapData.readResource(name);
				size = m.w + "×" + m.d;
			} catch (IOException ignored) {}
			String sz = size;
			Component label = Component.translatable("meiwaku.maps.name." + name);
			MapStore.Entry e = store.find(name);
			if (e == null) {
				src.sendSuccess(() -> Component.translatable("meiwaku.maps.list.entry.notbuilt", name, label, sz), false);
			} else {
				src.sendSuccess(() -> Component.translatable("meiwaku.maps.list.entry.built", name, label, sz,
					e.minX(), e.minY(), e.minZ(), e.maxX(), e.maxY(), e.maxZ()), false);
			}
		}
		src.sendSuccess(() -> Component.translatable("meiwaku.maps.list.town"), false);
		return NAMES.size();
	}

	private MapsCommands() {}
}
