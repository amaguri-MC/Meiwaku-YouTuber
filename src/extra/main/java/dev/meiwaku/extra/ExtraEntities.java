package dev.meiwaku.extra;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.extra.entity.RollingChairEntity;
import dev.meiwaku.extra.entity.SmokeBombEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** extra の実体: rolling_chair / smoke_bomb。 */
public final class ExtraEntities {
	public static final EntityType<RollingChairEntity> ROLLING_CHAIR = reg("rolling_chair",
		EntityType.Builder.<RollingChairEntity>of(RollingChairEntity::new, MobCategory.MISC)
			.sized(0.8F, 0.9F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<SmokeBombEntity> SMOKE_BOMB = reg("smoke_bomb",
		EntityType.Builder.<SmokeBombEntity>of(SmokeBombEntity::new, MobCategory.MISC)
			.sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).noSave());

	private static <T extends Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ExtraEntities() {}
}
