package dev.meiwaku.replay.client;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.replay.GhostAppearance;
import dev.meiwaku.core.replay.Recording;
import java.lang.reflect.Field;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 録画の EntitySnap からクライアント専用の実体（ゴースト）を作る。
 * - minecraft:player → Mannequin（スキンはプロフィールから。オンラインの人は表示中のタブ情報のスキン、居なければ名前から解決）
 * - minecraft:item → ItemEntity（extra = アイテムID）
 * - minecraft:falling_block → FallingBlockEntity（extra = ブロック状態。private フィールドを反射で設定）
 * - それ以外（meiwaku:npc / meiwaku:shopping_cart / minecraft:minecart ...）→ typeId の型をそのまま生成
 * 作れなければ null（呼び出し側が二度と試さない）。
 */
final class GhostFactory {
	private static EntityDataAccessor<ResolvableProfile> profileAccessor;
	private static EntityDataAccessor<Optional<Component>> descriptionAccessor;
	private static Field fallingBlockState;
	private static boolean reflected;

	static Entity create(ClientLevel level, Recording.EntitySnap s) {
		Entity e = createRaw(level, s);
		if (e != null) {
			try {
				GhostAppearance.apply(s.typeId(), e, s.extra());
			} catch (Throwable t) {
				Meiwaku.LOG.warn("GhostAppearance.apply に失敗 {}", s.typeId(), t);
			}
		}
		return e;
	}

	private static Entity createRaw(ClientLevel level, Recording.EntitySnap s) {
		try {
			return switch (s.typeId()) {
				case "minecraft:player" -> mannequin(level, s.name());
				case "minecraft:item" -> item(level, s);
				case "minecraft:falling_block" -> fallingBlock(level, s);
				default -> generic(level, s);
			};
		} catch (Throwable t) {
			Meiwaku.LOG.warn("リプレイのゴースト生成に失敗 {}", s.typeId(), t);
			return null;
		}
	}

	private static Entity generic(ClientLevel level, Recording.EntitySnap s) {
		Identifier id = Identifier.tryParse(s.typeId());
		if (id == null) return null;
		Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
		if (type.isEmpty()) return null;
		Entity e = type.get().create(level, EntitySpawnReason.LOAD);
		if (e == null) {
			// ピースフル等で敵モブが作れない場合は、名前付きの汎用の人型にする
			return mannequin(level, s.name().isEmpty() ? "?" : s.name());
		}
		if (!s.name().isEmpty() && e instanceof net.minecraft.world.entity.LivingEntity) {
			e.setCustomName(Component.literal(s.name()));
			e.setCustomNameVisible(true);
		}
		// meiwaku:npc の extra（役名）はクライアントからは設定できないので、そのままの見た目にする。
		return e;
	}

	private static Entity item(ClientLevel level, Recording.EntitySnap s) {
		Identifier id = Identifier.tryParse(s.extra());
		if (id == null) return null;
		Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
		if (item.isEmpty()) return null;
		return new ItemEntity(level, s.x(), s.y(), s.z(), new ItemStack(item.get()));
	}

	private static Entity fallingBlock(ClientLevel level, Recording.EntitySnap s) {
		FallingBlockEntity e = EntityTypes.FALLING_BLOCK.create(level, EntitySpawnReason.LOAD);
		if (e == null) return null;
		BlockState state = ReplayBlocks.parse(s.extra());
		if (state != null) {
			reflect();
			if (fallingBlockState != null) {
				try { fallingBlockState.set(e, state); } catch (IllegalAccessException ignored) { /* 砂のまま */ }
			}
		}
		return e;
	}

	private static Entity mannequin(ClientLevel level, String name) {
		Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.LOAD);
		if (m == null) return null;
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener conn = mc.getConnection();
		PlayerInfo info = conn == null || name.isEmpty() ? null : conn.getPlayerInfo(name);
		ResolvableProfile profile = info != null ? ResolvableProfile.createResolved(info.getProfile())
			: ResolvableProfile.createUnresolved(name.isEmpty() ? "Steve" : name);
		reflect();
		boolean ok = false;
		// 公開 API（Entity#setComponent → Mannequin#applyImplicitComponent）を先に試し、効いたか確かめる。
		try {
			m.setComponent(DataComponents.PROFILE, profile);
			ok = profile.equals(m.get(DataComponents.PROFILE));
		} catch (RuntimeException e) {
			Meiwaku.LOG.warn("Mannequin に PROFILE コンポーネントを設定できない: {}", e.toString());
		}
		if (!ok && profileAccessor != null) {
			m.getEntityData().set(profileAccessor, profile);
			ok = profile.equals(m.get(DataComponents.PROFILE));
		}
		if (!ok) Meiwaku.LOG.warn("ゴーストのスキンを設定できなかった（{}）。既定のスキンになる", name);
		if (descriptionAccessor != null) m.getEntityData().set(descriptionAccessor, Optional.empty());
		if (!name.isEmpty()) {
			m.setCustomName(Component.literal(name));
			m.setCustomNameVisible(true);
		}
		return m;
	}

	/** Mannequin のプロフィール／説明の DataAccessor と FallingBlockEntity#blockState は公開されていないので反射で取る。 */
	@SuppressWarnings("unchecked")
	private static void reflect() {
		if (reflected) return;
		reflected = true;
		try {
			Field f = Mannequin.class.getDeclaredField("DATA_PROFILE");
			f.setAccessible(true);
			profileAccessor = (EntityDataAccessor<ResolvableProfile>) f.get(null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Meiwaku.LOG.warn("Mannequin.DATA_PROFILE を取得できない（スキンは既定になる）", e);
		}
		try {
			Field f = Mannequin.class.getDeclaredField("DATA_DESCRIPTION");
			f.setAccessible(true);
			descriptionAccessor = (EntityDataAccessor<Optional<Component>>) f.get(null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Meiwaku.LOG.warn("Mannequin.DATA_DESCRIPTION を取得できない", e);
		}
		try {
			Field f = FallingBlockEntity.class.getDeclaredField("blockState");
			f.setAccessible(true);
			fallingBlockState = f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Meiwaku.LOG.warn("FallingBlockEntity.blockState を取得できない（落下ブロックは砂になる）", e);
		}
	}

	private GhostFactory() {}
}
