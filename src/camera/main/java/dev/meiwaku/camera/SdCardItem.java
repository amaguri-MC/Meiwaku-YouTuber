package dev.meiwaku.camera;

import dev.meiwaku.core.MeiwakuComponents;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** SDカード。録画クリップの ID（CLIPS）と使った長さ（USED_TICKS）を持つ。容量は {@link CameraItems#SD_CAPACITY_TICKS}。 */
public class SdCardItem extends Item {
	public SdCardItem(Properties properties) {
		super(properties);
	}

	public static int used(ItemStack stack) {
		return stack.getOrDefault(MeiwakuComponents.USED_TICKS, 0);
	}

	public static int remaining(ItemStack stack) {
		return Math.max(0, CameraItems.SD_CAPACITY_TICKS - used(stack));
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
			Consumer<Component> out, TooltipFlag flag) {
		List<UUID> clips = stack.getOrDefault(MeiwakuComponents.CLIPS, List.of());
		out.accept(Component.literal("残り " + TimeFmt.mmss(remaining(stack)) + " / " + TimeFmt.mmss(CameraItems.SD_CAPACITY_TICKS))
			.withStyle(ChatFormatting.GRAY));
		out.accept(Component.literal("撮った動画 " + clips.size() + " 本").withStyle(ChatFormatting.GRAY));
	}
}
