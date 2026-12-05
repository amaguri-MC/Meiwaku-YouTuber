package dev.meiwaku.venue;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.venue.item.MysteryDrinkItem;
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

/** venue のアイテム（ブロックは BlockItem）。medal / karaage / nikuman / drink_cup / mystery_drink は venue の追加アイテム。 */
public final class VenueItems {
	public static final Item MEDAL = reg("medal", Item::new, new Item.Properties().stacksTo(64));
	public static final Item KARAAGE = reg("karaage", Item::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build(),
			Consumable.builder().animation(ItemUseAnimation.EAT).consumeSeconds(1.2F).build()));
	public static final Item NIKUMAN = reg("nikuman", Item::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build(),
			Consumable.builder().animation(ItemUseAnimation.EAT).consumeSeconds(1.4F).build()));
	public static final Item DRINK_CUP = reg("drink_cup", Item::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).alwaysEdible().build(),
			Consumable.builder().animation(ItemUseAnimation.DRINK).consumeSeconds(1.2F).build())
		.usingConvertsTo(Items.GLASS_BOTTLE));
	public static final Item MYSTERY_DRINK = reg("mystery_drink", MysteryDrinkItem::new, new Item.Properties().stacksTo(16)
		.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build(),
			Consumable.builder().animation(ItemUseAnimation.DRINK).consumeSeconds(1.6F).build())
		.usingConvertsTo(Items.GLASS_BOTTLE));

	public static final Item AUTO_DOOR = block("auto_door", VenueBlocks.AUTO_DOOR);
	public static final Item HOT_SNACK_CASE = block("hot_snack_case", VenueBlocks.HOT_SNACK_CASE);
	public static final Item DRINK_BAR = block("drink_bar", VenueBlocks.DRINK_BAR);
	public static final Item CALL_BUTTON = block("call_button", VenueBlocks.CALL_BUTTON);
	public static final Item NOISE_METER = block("noise_meter", VenueBlocks.NOISE_METER);
	public static final Item VAULT_BOX = block("vault_box", VenueBlocks.VAULT_BOX);
	public static final Item GYM_MAT = block("gym_mat", VenueBlocks.GYM_MAT);
	public static final Item TRAIN_RAIL_MARKER = block("train_rail_marker", VenueBlocks.TRAIN_RAIL_MARKER);
	public static final Item TICKET_GATE = block("ticket_gate", VenueBlocks.TICKET_GATE);
	public static final Item FOUNTAIN_CORE = block("fountain_core", VenueBlocks.FOUNTAIN_CORE);
	public static final Item UFO_CATCHER = block("ufo_catcher", VenueBlocks.UFO_CATCHER);
	public static final Item PUNCHING_MACHINE = block("punching_machine", VenueBlocks.PUNCHING_MACHINE);
	public static final Item MEDAL_PUSHER = block("medal_pusher", VenueBlocks.MEDAL_PUSHER);
	public static final Item MOVIE_SEAT = block("movie_seat", VenueBlocks.MOVIE_SEAT);
	public static final Item MOVIE_SCREEN = block("movie_screen", VenueBlocks.MOVIE_SCREEN);

	private static Item reg(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	private static Item block(String name, Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
	}

	public static void init() {}

	private VenueItems() {}
}
