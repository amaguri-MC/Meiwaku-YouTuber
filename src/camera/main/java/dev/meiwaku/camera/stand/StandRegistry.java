package dev.meiwaku.camera.stand;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

/** カメラスタンド（item/entity camera_stand）と遠隔録画ボタン（item remote_button）の登録。 */
public final class StandRegistry {
	public static final ResourceKey<Item> STAND_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("camera_stand"));
	public static final ResourceKey<Item> REMOTE_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("remote_button"));

	public static final Item STAND_ITEM = Registry.register(BuiltInRegistries.ITEM, STAND_KEY,
		new CameraStandItem(new Item.Properties().setId(STAND_KEY).stacksTo(4)));
	public static final Item REMOTE_BUTTON = Registry.register(BuiltInRegistries.ITEM, REMOTE_KEY,
		new RemoteButtonItem(new Item.Properties().setId(REMOTE_KEY).stacksTo(1)));

	public static final EntityType<CameraStandEntity> CAMERA_STAND = reg("camera_stand",
		EntityType.Builder.<CameraStandEntity>of(CameraStandEntity::new, MobCategory.MISC)
			.sized(0.6F, 1.1F).clientTrackingRange(10).updateInterval(20));

	private static <T extends Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private StandRegistry() {}
}
