package dev.meiwaku.extra.service;

import dev.meiwaku.core.api.MapApi;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.extra.ExtraBlocks;
import dev.meiwaku.extra.ExtraItems;
import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import dev.meiwaku.extra.block.TrashBlock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * ゴミ拾いと片付け（炎上度を下げる「良いこと」）。
 * - ゴミ（block trash）がマップ内の床（プレイヤーの 32 ブロック以内）に時々湧く（同時 20 個まで）。拾うと 5 個ごとに TRASH_PICKUP。
 * - ゴミ袋（trash_bag）を持って拾うと袋の中身カウントが増える。コンポスター／大釜にゴミ袋を右クリックで捨てると追加で TRASH_PICKUP 1 回。
 * - 崩れて空になった商品棚（meiwaku:product_shelf の product=empty かつ stock!=empty）に、散らばった商品を拾った手持ちで右クリックすると棚が戻り CLEANUP。
 *   props のクラスは参照せず、BlockState のプロパティ名（product / stock）で判定する。
 */
public final class TrashService {
	public static final int MAX_TRASH = 20;
	private static final int SPAWN_INTERVAL = 20 * 20;   // 20 秒に 1 回試す（≒ 1 分に 3 個）
	private static final double SPAWN_RANGE = 32.0;
	private static final int PICKUPS_PER_EVENT = 5;
	private static final int SHELF_ITEMS_MIN = 3;
	private static final int SHELF_ITEMS_MAX = 8;

	private static final Set<Long> LIVE = new HashSet<>();          // 湧かせたゴミの位置（次元は問わず簡易管理。確認は毎回ブロックで行う）
	private static final Map<UUID, Integer> PICKED = new HashMap<>();
	private static final Map<UUID, Integer> BAG = new HashMap<>();
	private static final Identifier SHELF_ID = Identifier.fromNamespaceAndPath("meiwaku", "product_shelf");

	// ---------------------------------------------------------------- 湧き
	static void tick(MinecraftServer server) {
		if (server.getTickCount() % SPAWN_INTERVAL != 0) return;
		if (LIVE.size() >= MAX_TRASH) return;
		MapApi api = MapApi.get();
		if (api == null) return;
		var players = server.getPlayerList().getPlayers();
		if (players.isEmpty()) return;
		ServerPlayer p = players.get(server.overworld().getRandom().nextInt(players.size()));
		ServerLevel level = p.level();
		var r = level.getRandom();
		for (int attempt = 0; attempt < 12; attempt++) {
			double a = r.nextDouble() * Math.PI * 2.0, d = 4.0 + r.nextDouble() * (SPAWN_RANGE - 4.0);
			int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
			BlockPos floor = findFloor(level, x, p.blockPosition().getY(), z);
			if (floor == null) continue;
			Optional<String> map = api.mapAt(level, floor);
			if (map.isEmpty()) continue;
			TrashBlock.Kind kind = TrashBlock.Kind.values()[r.nextInt(TrashBlock.Kind.values().length)];
			level.setBlock(floor, ExtraBlocks.TRASH.defaultBlockState().setValue(TrashBlock.KIND, kind), 3);
			LIVE.add(floor.asLong());
			return;
		}
	}

	/** (x,z) の柱で、y±6 の範囲の「空気＋下が固い床」の位置（置ける場所）。 */
	private static BlockPos findFloor(ServerLevel level, int x, int y, int z) {
		for (int dy = 6; dy >= -6; dy--) {
			BlockPos mp = new BlockPos(x, y + dy, z);
			if (!level.hasChunkAt(mp)) return null;
			if (!level.getBlockState(mp).isAir()) continue;
			BlockPos below = new BlockPos(x, y + dy - 1, z);
			if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
			if (!level.getBlockState(new BlockPos(x, y + dy + 1, z)).isAir()) continue;
			return mp;
		}
		return null;
	}

	// ---------------------------------------------------------------- 拾う
	public static void pickup(ServerPlayer p, BlockPos pos) {
		ServerLevel level = p.level();
		if (!level.getBlockState(pos).is(ExtraBlocks.TRASH)) return;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		LIVE.remove(pos.asLong());
		Vec3 at = Vec3.atCenterOf(pos);
		Fx.sound(level, at, ExtraSounds.SHAKA, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.3F);
		Fx.particles(level, ParticleTypes.POOF, at, 4, 0.15, 0.1, 0.15, 0.01);
		boolean bag = holdsBag(p);
		if (bag) {
			int n = BAG.merge(p.getUUID(), 1, Integer::sum);
			p.sendSystemMessage(Component.literal("ゴミ袋 " + n + " 個目！"), true);
			Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, p.position().add(0.0, 1.0, 0.0), 3, 0.3, 0.2, 0.3, 0.0);
		} else {
			p.sendSystemMessage(Component.translatable("meiwaku.extra.trash.picked"), true);
		}
		int total = PICKED.merge(p.getUUID(), 1, Integer::sum);
		if (total % PICKUPS_PER_EVENT == 0) {
			Fx.prank(level, PrankType.TRASH_PICKUP, at, p.getUUID(), null, 1.0F, "ゴミ拾い");
		}
	}

	private static boolean holdsBag(Player p) {
		return p.getMainHandItem().is(ExtraItems.TRASH_BAG) || p.getOffhandItem().is(ExtraItems.TRASH_BAG);
	}

	// ---------------------------------------------------------------- 右クリックの割り込み（UseBlockCallback）
	public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		BlockState st = sl.getBlockState(pos);
		Block b = st.getBlock();
		// ゴミ袋を捨てる
		if (sp.getMainHandItem().is(ExtraItems.TRASH_BAG) && (b == Blocks.COMPOSTER || b == Blocks.CAULDRON)) {
			int n = BAG.getOrDefault(sp.getUUID(), 0);
			if (n <= 0) { sp.sendSystemMessage(Component.translatable("meiwaku.extra.trash.empty"), true); return InteractionResult.SUCCESS_SERVER; }
			BAG.remove(sp.getUUID());
			Vec3 at = Vec3.atCenterOf(pos);
			Fx.sound(sl, at, ExtraSounds.SHAKA, 1.0F, 0.7F);
			Fx.particles(sl, ParticleTypes.HAPPY_VILLAGER, at.add(0.0, 0.6, 0.0), 8, 0.3, 0.2, 0.3, 0.0);
			sp.sendSystemMessage(Component.literal("ゴミ袋の " + n + " 個をゴミ箱へ！"), true);
			Fx.prank(sl, PrankType.TRASH_PICKUP, at, sp.getUUID(), null, 1.0F, "ゴミ箱");
			return InteractionResult.SUCCESS_SERVER;
		}
		// 崩れた商品棚を戻す
		if (BuiltInRegistries.BLOCK.getKey(b).equals(SHELF_ID)) return restockShelf(sp, sl, pos, st);
		return InteractionResult.PASS;
	}

	private static Property<?> prop(BlockState st, String name) {
		for (Property<?> p : st.getProperties()) if (p.getName().equals(name)) return p;
		return null;
	}

	private static String propValue(BlockState st, Property<?> p) {
		return valueName(p, st.getValue(p));
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static String valueName(Property p, Comparable v) {
		return p.getName(v);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static BlockState withValueOf(BlockState st, Property target, Property source) {
		return st.setValue(target, st.getValue(source));
	}

	/** 商品名（stock の状態名）→ その商品のアイテム。 */
	private static Optional<Item> productItem(String name) {
		String id = switch (name) {
			case "snack" -> "minecraft:cookie";
			case "drink" -> "minecraft:glass_bottle";
			case "cola" -> "meiwaku:cola";
			case "toy" -> "minecraft:slime_ball";
			case "toilet_paper" -> "minecraft:paper";
			case "veggie" -> "minecraft:carrot";
			case "appliance" -> "minecraft:clock";
			default -> null;
		};
		return id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(Identifier.parse(id));
	}

	private static InteractionResult restockShelf(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState st) {
		Property<?> product = prop(st, "product"), stock = prop(st, "stock");
		if (product == null || stock == null) return InteractionResult.PASS;
		String cur = propValue(st, product), stk = propValue(st, stock);
		if (!cur.equals("empty") || stk.equals("empty")) return InteractionResult.PASS;
		Optional<Item> item = productItem(stk);
		if (item.isEmpty()) return InteractionResult.PASS;
		int have = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.is(item.get())) have += s.getCount();
		}
		if (have < SHELF_ITEMS_MIN) {
			p.sendSystemMessage(Component.literal("散らばった商品を " + SHELF_ITEMS_MIN + " 個以上拾ってから戻そう（いま " + have + " 個）"), true);
			return InteractionResult.SUCCESS_SERVER;
		}
		int need = Math.min(have, SHELF_ITEMS_MAX);
		for (int i = 0; i < p.getInventory().getContainerSize() && need > 0; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.is(item.get())) continue;
			int take = Math.min(need, s.getCount());
			s.shrink(take);
			need -= take;
		}
		level.setBlock(pos, withValueOf(st, product, stock), 3);
		Vec3 at = Vec3.atCenterOf(pos);
		Fx.sound(level, at, ExtraSounds.SHAKA, 1.0F, 1.2F);
		Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, at.add(0.0, 0.5, 0.0), 10, 0.4, 0.4, 0.4, 0.0);
		p.sendSystemMessage(Component.translatable("meiwaku.extra.cleanup.shelf"), true);
		Fx.prank(level, PrankType.CLEANUP, at, p.getUUID(), null, 1.0F, "商品棚");
		return InteractionResult.SUCCESS_SERVER;
	}

	static void clear() { LIVE.clear(); PICKED.clear(); BAG.clear(); }

	private TrashService() {}
}
