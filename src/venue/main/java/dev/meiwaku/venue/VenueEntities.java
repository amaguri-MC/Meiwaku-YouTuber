package dev.meiwaku.venue;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.venue.entity.TrainEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** venue の実体: train（電車）。 */
public final class VenueEntities {
	public static final EntityType<TrainEntity> TRAIN = reg("train",
		EntityType.Builder.<TrainEntity>of(TrainEntity::new, MobCategory.MISC)
			.sized(1.0F, 0.3F).clientTrackingRange(12).updateInterval(200).noSave());

	private static <T extends Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
	}

	public static void init() {}

	private VenueEntities() {}
}
