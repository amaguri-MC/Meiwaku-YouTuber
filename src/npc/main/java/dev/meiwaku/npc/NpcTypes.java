package dev.meiwaku.npc;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 実体タイプ npc / car。MISC なのでピースフルでも消えず、自然スポーンもしない。 */
public final class NpcTypes {
	public static final EntityType<NpcEntity> NPC = register("npc",
		EntityType.Builder.<NpcEntity>of(NpcEntity::new, MobCategory.MISC)
			.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(2).noLootTable());
	public static final EntityType<CarEntity> CAR = register("car",
		EntityType.Builder.<CarEntity>of(CarEntity::new, MobCategory.MISC)
			.sized(2.0F, 1.6F).eyeHeight(1.2F).clientTrackingRange(10).updateInterval(1).noLootTable());

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {}

	private NpcTypes() {}
}
