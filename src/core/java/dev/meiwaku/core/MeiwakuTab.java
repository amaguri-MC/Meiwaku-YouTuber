package dev.meiwaku.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** クリエイティブタブ「迷惑系YouTuber」。各担当は自分の init で {@link #add} を呼ぶだけ。 */
public final class MeiwakuTab {
	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Meiwaku.id("main"));
	private static final List<Supplier<? extends ItemLike>> ITEMS = new ArrayList<>();
	/** タブのアイコンにする品（camera 担当の camera アイテム。無ければ紙）。 */
	private static Supplier<? extends ItemLike> icon = () -> Items.PAPER;

	public static synchronized void add(Supplier<? extends ItemLike> item) { ITEMS.add(item); }
	public static void setIcon(Supplier<? extends ItemLike> item) { icon = item; }

	static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.meiwaku.main"))
			.icon(() -> new ItemStack(icon.get()))
			.displayItems((params, out) -> {
				for (Supplier<? extends ItemLike> s : ITEMS) out.accept(s.get());
			})
			.build());
	}

	private MeiwakuTab() {}
}
