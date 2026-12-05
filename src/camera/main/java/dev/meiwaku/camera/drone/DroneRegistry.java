package dev.meiwaku.camera.drone;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

/** ドローンの登録（item drone / entity drone / 音）。 */
public final class DroneRegistry {
	public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("drone"));
	public static final Item DRONE_ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
		new DroneItem(new Item.Properties().setId(ITEM_KEY).stacksTo(4)));

	public static final EntityType<DroneEntity> DRONE = reg("drone",
		EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC)
			.sized(0.6F, 0.25F).eyeHeight(0.1F).clientTrackingRange(10).updateInterval(1));

	/** プロペラ音（0.5秒＝10tick のつなぎ目なしループ。飛行中10tickごとに鳴らす）。 */
	public static final SoundEvent PROP = sound("camera.drone_prop");
	public static final SoundEvent CRASH = sound("camera.drone_crash");

	private static <T extends Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
	}

	private static SoundEvent sound(String name) {
		var id = Meiwaku.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private DroneRegistry() {}
}
