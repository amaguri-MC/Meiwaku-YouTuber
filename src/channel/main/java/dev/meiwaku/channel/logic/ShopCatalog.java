package dev.meiwaku.channel.logic;

import java.util.List;

/**
 * ショップの品揃え（MC非依存）。id は meiwaku 名前空間のアイテム ID。
 * 実際に登録されていない ID は ChannelService 側で除外する（他担当の実装待ちでも落ちない）。
 */
public final class ShopCatalog {
	public record Entry(String id, int price) {}

	public static final List<Entry> ENTRIES = List.of(
		new Entry("sd_card", 100),
		new Entry("camera", 3000),
		new Entry("mentos", 120),
		new Entry("cola", 150),
		new Entry("party_popper", 150),
		new Entry("banana_peel", 200),
		new Entry("paint_balloon", 300),
		new Entry("toy_spider", 350),
		new Entry("whoopee_cushion", 400),
		new Entry("air_horn", 600),
		new Entry("shopping_cart", 800),
		new Entry("megaphone", 1200),
		new Entry("fire_extinguisher", 1500),
		// 第2弾
		new Entry("alarm_clock", 300),
		new Entry("cardboard_box", 250),
		new Entry("rolling_chair", 500),
		new Entry("smoke_bomb", 700),
		new Entry("slime_bucket", 900),
		new Entry("staff_uniform", 1000),
		new Entry("pa_microphone", 1800),
		new Entry("drone", 4000),
		// camera 担当の機材
		new Entry("camera_stand", 1500),
		new Entry("remote_button", 800),
		new Entry("trash_bag", 50));

	/** 買えない（表に無い）なら -1。 */
	public static int price(String id) {
		for (Entry e : ENTRIES) if (e.id().equals(id)) return e.price();
		return -1;
	}

	private ShopCatalog() {}
}
