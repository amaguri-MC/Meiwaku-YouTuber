package dev.meiwaku.props;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.props.entity.PaintBalloonEntity;
import dev.meiwaku.props.entity.SeatEntity;
import dev.meiwaku.props.entity.ShoppingCartEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** props の実体: shopping_cart / seat（見えない座席） / paint_balloon。 */
public final class ModEntities {
	public static final EntityType<ShoppingCartEntity> SHOPPING_CART = reg("shopping_cart",
		EntityType.Builder.<ShoppingCartEntity>of(ShoppingCartEntity::new, MobCategory.MISC)
			.sized(0.9F, 1.0F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<SeatEntity> SEAT = reg("seat",
		EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
			.sized(0.1F, 0.1F).clientTrackingRange(8).updateInterval(2).noSave().noSummon());
	public static final EntityType<PaintBalloonEntity> PAINT_BALLOON = reg("paint_balloon",
		EntityType.Builder.<PaintBalloonEntity>of(PaintBalloonEntity::new, MobCategory.MISC)
			.sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10).noSave());

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, b.build(key));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ModEntities() {}
}
