package dev.meiwaku.camera;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.MeiwakuComponents;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;

/** カメラ担当のアイテムと効果音の登録。 */
public final class CameraItems {
	/** SDカード1枚の容量（tick）。30秒。 */
	public static final int SD_CAPACITY_TICKS = 600;

	public static final ResourceKey<Item> CAMERA_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("camera"));
	public static final ResourceKey<Item> SD_CARD_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("sd_card"));

	public static final Item CAMERA = Registry.register(BuiltInRegistries.ITEM, CAMERA_KEY,
		new CameraItem(new Item.Properties().setId(CAMERA_KEY).stacksTo(1)));
	public static final Item SD_CARD = Registry.register(BuiltInRegistries.ITEM, SD_CARD_KEY,
		new SdCardItem(new Item.Properties().setId(SD_CARD_KEY).stacksTo(1)
			.component(MeiwakuComponents.CLIPS, List.of())
			.component(MeiwakuComponents.USED_TICKS, 0)));

	public static final SoundEvent REC_START = sound("camera.rec_start");
	public static final SoundEvent REC_STOP = sound("camera.rec_stop");
	public static final SoundEvent SD_FULL = sound("camera.sd_full");

	private static SoundEvent sound(String name) {
		var id = Meiwaku.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private CameraItems() {}
}
