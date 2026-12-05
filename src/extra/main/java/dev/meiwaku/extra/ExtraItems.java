package dev.meiwaku.extra;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.extra.item.PaMicrophoneItem;
import dev.meiwaku.extra.item.RollingChairItem;
import dev.meiwaku.extra.item.SlimeBucketItem;
import dev.meiwaku.extra.item.SmokeBombItem;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;

/** extra のアイテム（CONTRACT の ID）。ブロックは BlockItem。 */
public final class ExtraItems {
	public static final Item PA_MICROPHONE = reg("pa_microphone", PaMicrophoneItem::new, new Item.Properties().stacksTo(1));
	/** 胸装備: 着ると店員になりすまし。見た目は装備モデル assets/meiwaku/equipment/staff_uniform.json（エプロン）。 */
	public static final Item STAFF_UNIFORM = reg("staff_uniform", Item::new, new Item.Properties().stacksTo(1)
		.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).setAsset(asset("staff_uniform")).build()));
	/** 頭装備: かぶると大きな段ボール箱。見た目は装備モデル assets/meiwaku/equipment/cardboard_box.json。 */
	public static final Item CARDBOARD_BOX = reg("cardboard_box", Item::new, new Item.Properties().stacksTo(1)
		.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setAsset(asset("cardboard_box")).build()));
	public static final Item SLIME_BUCKET = reg("slime_bucket", SlimeBucketItem::new, new Item.Properties().stacksTo(8));
	/** ゴミ袋（ショップで 50 円。スタート時には渡さない）。 */
	public static final Item TRASH_BAG = reg("trash_bag", Item::new, new Item.Properties().stacksTo(16));
	public static final Item SMOKE_BOMB = reg("smoke_bomb", SmokeBombItem::new, new Item.Properties().stacksTo(16));
	public static final Item ROLLING_CHAIR = reg("rolling_chair", RollingChairItem::new, new Item.Properties().stacksTo(4));

	// --- ブロックのアイテム
	public static final Item PA_CONSOLE = block("pa_console", ExtraBlocks.PA_CONSOLE);
	public static final Item ELEVATOR_PANEL = block("elevator_panel", ExtraBlocks.ELEVATOR_PANEL);
	public static final Item ALARM_CLOCK = block("alarm_clock", ExtraBlocks.ALARM_CLOCK);

	private static ResourceKey<EquipmentAsset> asset(String name) {
		return ResourceKey.create(EquipmentAssets.ROOT_ID, Meiwaku.id(name));
	}

	private static Item reg(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	private static Item block(String name, Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ExtraItems() {}
}
