package dev.meiwaku.props.block;

import dev.meiwaku.props.ModItems;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** 商品棚の商品（CONTRACT の product 状態: snack drink cola toy toilet_paper veggie appliance empty）。 */
public enum ShelfProduct implements StringRepresentable {
	SNACK("snack", () -> Items.COOKIE),
	DRINK("drink", () -> Items.GLASS_BOTTLE),
	COLA("cola", () -> ModItems.COLA),
	TOY("toy", () -> Items.SLIME_BALL),
	TOILET_PAPER("toilet_paper", () -> Items.PAPER),
	VEGGIE("veggie", () -> Items.CARROT),
	APPLIANCE("appliance", () -> Items.CLOCK),
	EMPTY("empty", () -> Items.AIR);

	private final String name;
	private final Supplier<Item> item;

	ShelfProduct(String name, Supplier<Item> item) {
		this.name = name;
		this.item = item;
	}

	public Item item() { return this.item.get(); }

	public boolean isEmpty() { return this == EMPTY; }

	public String langKey() { return "meiwaku.props.product." + this.name; }

	/** creative での切り替え用（empty を飛ばして巡回）。 */
	public ShelfProduct next() {
		ShelfProduct[] all = values();
		return all[(this.ordinal() + 1) % (all.length - 1)];
	}

	@Override
	public String getSerializedName() { return this.name; }
}
