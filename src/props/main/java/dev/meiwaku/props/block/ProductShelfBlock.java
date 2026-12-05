package dev.meiwaku.props.block;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.service.PropsTicker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

/**
 * 商品棚。強い衝撃（カート激突・爆発・コーラ噴射・殴りまくり）で空になって商品をぶちまけ、隣の棚へドミノ（最大8台）。
 * 5分で補充。右クリックで商品を1個取れる。
 */
public class ProductShelfBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<ShelfProduct> PRODUCT = EnumProperty.create("product", ShelfProduct.class);
	/** 崩壊前の商品（empty のときだけ意味を持つ。補充でここへ戻る）。 */
	public static final EnumProperty<ShelfProduct> STOCK = EnumProperty.create("stock", ShelfProduct.class);

	public static final int RESTOCK_TICKS = 20 * 60 * 5;
	private static final int MAX_CHAIN = 8;
	private static final int PUNCHES_TO_COLLAPSE = 6;

	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 2, 16, 16, 16));
	/** 殴った回数（棚の位置→[回数, 最後のtick]）。 */
	private static final Map<Long, long[]> PUNCHES = new HashMap<>();

	public ProductShelfBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any()
			.setValue(FACING, Direction.NORTH).setValue(PRODUCT, ShelfProduct.SNACK).setValue(STOCK, ShelfProduct.SNACK));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PRODUCT, STOCK);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES.get(state.getValue(FACING));
	}

	// ---------------------------------------------------------------- 右クリック・殴り
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (player.isCreative() && player.isSecondaryUseActive()) {
			ShelfProduct next = state.getValue(PRODUCT).next();
			level.setBlock(pos, state.setValue(PRODUCT, next).setValue(STOCK, next), 3);
			if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("meiwaku.props.shelf.cycled", Component.translatable(next.langKey())), true);
			return InteractionResult.SUCCESS_SERVER;
		}
		ShelfProduct p = state.getValue(PRODUCT);
		if (p.isEmpty()) return InteractionResult.SUCCESS_SERVER;
		ItemStack st = new ItemStack(p.item());
		if (!player.getInventory().add(st)) player.drop(st, false);
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.0F + level.getRandom().nextFloat() * 0.3F);
		if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("meiwaku.props.shelf.take", Component.translatable(p.langKey())), true);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** 殴ると商品が1個落ちる（PRODUCT_SCATTER）。連打すると崩壊。 */
	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!(level instanceof ServerLevel sl) || state.getValue(PRODUCT).isEmpty()) return;
		long now = sl.getServer().getTickCount();
		long[] rec = PUNCHES.computeIfAbsent(pos.asLong(), k -> new long[] {0, now});
		if (now - rec[1] > 60) rec[0] = 0;
		rec[0]++;
		rec[1] = now;
		Vec3 at = Vec3.atCenterOf(pos);
		Direction f = state.getValue(FACING);
		spawnProducts(sl, state.getValue(PRODUCT), at.add(f.getStepX() * 0.6, 0.2, f.getStepZ() * 0.6), 1, f, 0.15);
		Fx.sound(sl, at, ModSounds.PAPER, 0.5F, 1.4F);
		Fx.prank(sl, PrankType.PRODUCT_SCATTER, at, player.getUUID(), null, 1.0F, Component.translatable(state.getValue(PRODUCT).langKey()).getString());
		if (rec[0] >= PUNCHES_TO_COLLAPSE) {
			PUNCHES.remove(pos.asLong());
			collapse(sl, pos, player.getUUID(), 1.0F);
		}
	}

	/** 爆発では壊れず、崩壊する。 */
	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> dropper) {
		UUID actor = explosion.getIndirectSourceEntity() != null ? explosion.getIndirectSourceEntity().getUUID() : null;
		collapse(level, pos, actor, 1.5F);
	}

	// ---------------------------------------------------------------- 補充
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PRODUCT).isEmpty() && !state.getValue(STOCK).isEmpty()) {
			level.setBlock(pos, state.setValue(PRODUCT, state.getValue(STOCK)), 3);
			Fx.sound(level, Vec3.atCenterOf(pos), ModSounds.PAPER, 0.4F, 1.2F);
		}
	}

	// ---------------------------------------------------------------- 崩壊
	/** 位置の近く（3x3x2）にある棚を探して崩壊させる。カート衝突・コーラ噴射から使う。 */
	public static int collapseNear(ServerLevel level, Vec3 at, UUID actor, float intensity) {
		BlockPos c = BlockPos.containing(at);
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
			BlockPos p = c.offset(dx, dy, dz);
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof ProductShelfBlock && !s.getValue(PRODUCT).isEmpty()) {
				double d = Vec3.atCenterOf(p).distanceToSqr(at);
				if (d < bd) { bd = d; best = p; }
			}
		}
		return best == null ? 0 : collapse(level, best, actor, intensity);
	}

	/** start から連鎖して最大8台を崩壊（ドミノ）。SHELF_COLLAPSE（intensity=倒れた台数）を出す。倒れた台数を返す。 */
	public static int collapse(ServerLevel level, BlockPos start, UUID actor, float baseIntensity) {
		BlockState s0 = level.getBlockState(start);
		if (!(s0.getBlock() instanceof ProductShelfBlock) || s0.getValue(PRODUCT).isEmpty()) return 0;
		List<BlockPos> chain = new ArrayList<>();
		chain.add(start.immutable());
		for (int i = 0; i < chain.size() && chain.size() < MAX_CHAIN; i++) {
			BlockPos p = chain.get(i);
			for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN}) {
				if (chain.size() >= MAX_CHAIN) break;
				BlockPos q = p.relative(d);
				BlockState qs = level.getBlockState(q);
				if (qs.getBlock() instanceof ProductShelfBlock && !qs.getValue(PRODUCT).isEmpty() && !chain.contains(q)) chain.add(q.immutable());
			}
		}
		Vec3 center = Vec3.atCenterOf(start);
		String detail = Component.translatable(s0.getValue(PRODUCT).langKey()).getString();
		for (int i = 0; i < chain.size(); i++) {
			BlockPos p = chain.get(i);
			PropsTicker.later(level, i * 3, () -> collapseOne(level, p));
		}
		Fx.prank(level, PrankType.SHELF_COLLAPSE, center, actor, null, (float) chain.size() + Math.max(0.0F, baseIntensity - 1.0F), detail);
		return chain.size();
	}

	private static void collapseOne(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof ProductShelfBlock) || s.getValue(PRODUCT).isEmpty()) return;
		ShelfProduct old = s.getValue(PRODUCT);
		Direction f = s.getValue(FACING);
		level.setBlock(pos, s.setValue(STOCK, old).setValue(PRODUCT, ShelfProduct.EMPTY), 3);
		level.scheduleTick(pos, s.getBlock(), RESTOCK_TICKS);
		Vec3 c = Vec3.atCenterOf(pos);
		Vec3 front = c.add(f.getStepX() * 0.7, -0.2, f.getStepZ() * 0.7);
		spawnProducts(level, old, front, 8 + level.getRandom().nextInt(5), f, 0.35);
		Fx.particles(level, ParticleTypes.POOF, front.add(0, 0.6, 0), 12, 0.5, 0.6, 0.5, 0.04);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 0.6F + level.getRandom().nextFloat() * 0.3F);
		Fx.sound(level, c, ModSounds.CRASH, 0.7F, 1.1F);
		// 倒れる側にいる実体を押し出す
		AABB box = new AABB(pos).inflate(0.6).move(f.getStepX() * 1.0, 0.0, f.getStepZ() * 1.0);
		for (Entity e : level.getEntities((Entity) null, box, x -> x.isAlive() && !(x instanceof ItemEntity))) {
			e.setDeltaMovement(e.getDeltaMovement().add(f.getStepX() * 0.5, 0.25, f.getStepZ() * 0.5));
			e.hurtMarked = true;
		}
	}

	/** 商品らしいアイテム実体をばらまく（拾えるが数秒で消える）。 */
	public static void spawnProducts(ServerLevel level, ShelfProduct p, Vec3 at, int count, Direction dir, double spread) {
		if (p.isEmpty()) return;
		RandomSource r = level.getRandom();
		for (int i = 0; i < count; i++) {
			ItemEntity ie = new ItemEntity(level, at.x + (r.nextDouble() - 0.5) * 0.6, at.y + 0.2 + r.nextDouble() * 0.6, at.z + (r.nextDouble() - 0.5) * 0.6,
				new ItemStack(p.item()),
				dir.getStepX() * spread + (r.nextDouble() - 0.5) * spread, 0.15 + r.nextDouble() * 0.25, dir.getStepZ() * spread + (r.nextDouble() - 0.5) * spread);
			ie.setPickUpDelay(15);
			level.addFreshEntity(ie);
			PropsTicker.expire(level, ie, 100 + r.nextInt(80));
		}
	}
}
