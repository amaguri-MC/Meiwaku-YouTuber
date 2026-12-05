package dev.meiwaku.props;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.props.item.AirHornItem;
import dev.meiwaku.props.item.ColaItem;
import dev.meiwaku.props.item.FireExtinguisherItem;
import dev.meiwaku.props.item.MegaphoneItem;
import dev.meiwaku.props.item.MentosItem;
import dev.meiwaku.props.item.PaintBalloonItem;
import dev.meiwaku.props.item.PartyPopperItem;
import dev.meiwaku.props.item.ShoppingCartItem;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.Block;

/** props のアイテム（CONTRACT の ID）。ブロックは BlockItem。 */
public final class ModItems {
	// --- 道具
	public static final Item MENTOS = reg("mentos", MentosItem::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build(),
			Consumable.builder().animation(ItemUseAnimation.EAT).consumeSeconds(0.8F).build()));
	public static final Item COLA = reg("cola", ColaItem::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2F).alwaysEdible().build(),
			Consumable.builder().animation(ItemUseAnimation.DRINK).consumeSeconds(1.6F).build())
		.usingConvertsTo(Items.GLASS_BOTTLE));
	public static final Item SHOPPING_CART = reg("shopping_cart", ShoppingCartItem::new, new Item.Properties().stacksTo(4));
	public static final Item AIR_HORN = reg("air_horn", AirHornItem::new, new Item.Properties().stacksTo(1));
	public static final Item PARTY_POPPER = reg("party_popper", PartyPopperItem::new, new Item.Properties().stacksTo(16));
	public static final Item PAINT_BALLOON = reg("paint_balloon", PaintBalloonItem::new, new Item.Properties().stacksTo(16));
	public static final Item MEGAPHONE = reg("megaphone", MegaphoneItem::new, new Item.Properties().stacksTo(1));
	public static final Item FIRE_EXTINGUISHER = reg("fire_extinguisher", FireExtinguisherItem::new, new Item.Properties().stacksTo(1));

	// --- ブロックのアイテム
	public static final Item WHOOPEE_CUSHION = block("whoopee_cushion", ModBlocks.WHOOPEE_CUSHION);
	public static final Item BANANA_PEEL = block("banana_peel", ModBlocks.BANANA_PEEL);
	public static final Item TOY_SPIDER = block("toy_spider", ModBlocks.TOY_SPIDER);
	public static final Item COLA_BOTTLE = block("cola_bottle", ModBlocks.COLA_BOTTLE);
	public static final Item PRODUCT_SHELF = block("product_shelf", ModBlocks.PRODUCT_SHELF);
	public static final Item CHAIR = block("chair", ModBlocks.CHAIR);
	public static final Item OFFICE_CHAIR = block("office_chair", ModBlocks.OFFICE_CHAIR);
	public static final Item SOFA = block("sofa", ModBlocks.SOFA);
	public static final Item SCHOOL_CHAIR = block("school_chair", ModBlocks.SCHOOL_CHAIR);
	public static final Item OFFICE_DESK = block("office_desk", ModBlocks.OFFICE_DESK);
	public static final Item TEACHER_DESK = block("teacher_desk", ModBlocks.TEACHER_DESK);
	public static final Item CASH_REGISTER = block("cash_register", ModBlocks.CASH_REGISTER);
	public static final Item COPY_MACHINE = block("copy_machine", ModBlocks.COPY_MACHINE);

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

	private ModItems() {}
}
