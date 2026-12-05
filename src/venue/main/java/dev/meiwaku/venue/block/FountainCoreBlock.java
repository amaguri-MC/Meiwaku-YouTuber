package dev.meiwaku.venue.block;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 噴水の中心。水が上がる粒子を常時出す。cola（meiwaku:cola）を右クリック → mentos（meiwaku:mentos）を右クリックで
 * 15ブロックの超巨大噴射（10秒）＋周囲の実体を押し上げ＋ FOUNTAIN_GEYSER。phase 0=通常 / 1=コーラ投入済み / 2=噴射中。
 * アイテムは props のクラスを参照せず、文字列の ID で BuiltInRegistries から引く。
 */
public class FountainCoreBlock extends Block {
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);
	public static final int HEIGHT = 15;
	public static final int ERUPT_STEPS = 100;          // 2tick × 100 = 10秒
	private static final int COLA_COLOR = 0x6B3A1A;
	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 10, 12);
	private static final Map<Long, int[]> STATE = new HashMap<>();   // [残りステップ, actor の下位は別管理]
	private static final Map<Long, java.util.UUID> ACTOR = new HashMap<>();

	public FountainCoreBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(PHASE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(PHASE); }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

	private static boolean isItem(ItemStack s, String path) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(Meiwaku.MODID, path)).map(i -> s.is(i)).orElse(false);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean cola = isItem(stack, "cola"), mentos = isItem(stack, "mentos");
		if (!cola && !mentos) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		int phase = state.getValue(PHASE);
		if (phase == 2) return InteractionResult.SUCCESS_SERVER;
		Vec3 c = Vec3.atCenterOf(pos);
		if (cola && phase == 0) {
			level.setBlock(pos, state.setValue(PHASE, 1), 3);
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
				ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
				if (!player.getInventory().add(bottle)) player.drop(bottle, false);
			}
			Fx.sound(sl, c, VenueSounds.POUR, 1.0F, 0.8F);
			Fx.particles(sl, new DustParticleOptions(COLA_COLOR, 1.5F), c.add(0, 0.7, 0), 20, 0.3, 0.2, 0.3, 0.0);
			Fx.overlay(player, "噴水にコーラを注いだ… 次はメントス！");
			return InteractionResult.SUCCESS_SERVER;
		}
		if (mentos) {
			if (phase == 0) { Fx.overlay(player, "先にコーラを入れよう"); return InteractionResult.SUCCESS_SERVER; }
			if (!player.getAbilities().instabuild) stack.shrink(1);
			erupt(sl, pos, state, player);
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	private void erupt(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		level.setBlock(pos, state.setValue(PHASE, 2), 3);
		long key = VenueBlock.key(level, pos);
		STATE.put(key, new int[] {ERUPT_STEPS});
		ACTOR.put(key, player.getUUID());
		Vec3 c = Vec3.atCenterOf(pos);
		Fx.sound(level, c, VenueSounds.FOUNTAIN, 2.5F, 0.8F);
		level.scheduleTick(pos, this, 2);
		LivingEntity victim = null;
		for (Entity e : Fx.npcs(level, c, NpcRole.PARK_VISITOR, 24.0)) {
			if (!(e instanceof dev.meiwaku.core.npc.MeiwakuNpc n)) continue;
			n.react(level.getRandom().nextBoolean() ? Reaction.LAUGH : Reaction.FLEE, player);
			if (victim == null && e instanceof LivingEntity le) victim = le;
		}
		Fx.prank(level, PrankType.FOUNTAIN_GEYSER, c.add(0, 2, 0), player.getUUID(), victim, 2.0F, "コーラ");
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PHASE) != 2) return;
		long key = VenueBlock.key(level, pos);
		int[] st = STATE.get(key);
		if (st == null || --st[0] < 0) {
			STATE.remove(key); ACTOR.remove(key);
			level.setBlock(pos, state.setValue(PHASE, 0), 3);
			return;
		}
		Vec3 c = Vec3.atBottomCenterOf(pos);
		DustParticleOptions dust = new DustParticleOptions(COLA_COLOR, 2.4F);
		for (int k = 0; k < HEIGHT; k++) {
			double y = c.y + 0.8 + k;
			double w = 0.18 + k * 0.025;
			level.sendParticles(dust, c.x, y, c.z, 3, w, 0.4, w, 0.0);
			if (k % 3 == 0) level.sendParticles(ParticleTypes.SPLASH, c.x, y, c.z, 4, w, 0.3, w, 0.15);
		}
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + HEIGHT + 0.5, c.z, 8, 0.7, 0.2, 0.7, 0.03);
		if (st[0] % 20 == 0) Fx.sound(level, c, VenueSounds.FOUNTAIN, 2.0F, 0.9F);
		AABB col = new AABB(c.x - 2.0, c.y, c.z - 2.0, c.x + 2.0, c.y + HEIGHT, c.z + 2.0);
		List<Entity> list = level.getEntities((Entity) null, col, e -> e.isAlive() && !e.isSpectator());
		for (Entity e : list) {
			Vec3 v = e.getDeltaMovement();
			e.setDeltaMovement(v.x * 0.85, Math.min(0.9, v.y + 0.35), v.z * 0.85);
			e.hurtMarked = true;
			e.fallDistance = 0.0;
		}
		level.scheduleTick(pos, this, 2);
	}

	/** 常時: 水が上がる（クライアント）。 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		double x = pos.getX() + 0.5, y = pos.getY() + 0.7, z = pos.getZ() + 0.5;
		int n = state.getValue(PHASE) == 2 ? 6 : 3;
		for (int i = 0; i < n; i++) {
			level.addParticle(ParticleTypes.SPLASH, x + (random.nextDouble() - 0.5) * 0.3, y, z + (random.nextDouble() - 0.5) * 0.3,
				(random.nextDouble() - 0.5) * 0.08, 0.35 + random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.08);
		}
		if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.FALLING_WATER, x + (random.nextDouble() - 0.5) * 1.2, y + 1.6, z + (random.nextDouble() - 0.5) * 1.2, 0, 0, 0);
		if (state.getValue(PHASE) == 1) level.addParticle(new DustParticleOptions(COLA_COLOR, 1.2F), x, y + 0.2, z, 0, 0.05, 0);
	}

	public static void clear() { STATE.clear(); ACTOR.clear(); }
}
