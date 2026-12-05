package dev.meiwaku.venue.block;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * UFOキャッチャー（2ブロック高。maps は下側だけ置く）。右クリックでクレーン（約3秒。確率で景品＝ランダムなアイテム）。
 * 殴って揺らすと景品が落ちる＋警告ブザー＋ ARCADE_SHAKE、ARCADE_STAFF が怒る。crane: 0=待機 / 1=降下 / 2=つかんで上昇。
 */
public class UfoCatcherBlock extends TallBlock implements Punchable {
	public static final IntegerProperty CRANE = IntegerProperty.create("crane", 0, 2);
	private static final ItemLike[] PRIZES = {Items.COOKIE, Items.CAKE, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE, Items.SLIME_BALL,
		Items.EMERALD, Items.GOLD_INGOT, Items.GOLDEN_CARROT, Items.DIAMOND, Items.ENDER_PEARL, Items.FIREWORK_ROCKET, Items.NAME_TAG};
	private static final Cooldown<Long> SHAKE_CD = new Cooldown<>(40);
	private static final Map<Long, Boolean> WIN = new HashMap<>();

	public UfoCatcherBlock(Properties props) {
		super(props, Block.box(0, 0, 0, 16, 16, 16));
		this.registerDefaultState(this.defaultBlockState().setValue(CRANE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(CRANE);
	}

	private static BlockPos lower(BlockState s, BlockPos p) { return s.getValue(UPPER) ? p.below() : p; }

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		BlockPos lp = lower(state, pos);
		BlockState ls = sl.getBlockState(lp);
		if (!ls.is(this)) return InteractionResult.PASS;
		this.ensureUpper(ls, sl, lp);
		if (ls.getValue(CRANE) != 0) return InteractionResult.SUCCESS_SERVER;
		setBoth(sl, lp, ls, CRANE, 1);
		WIN.put(key(sl, lp), sl.getRandom().nextInt(100) < 35);
		Fx.sound(sl, Vec3.atCenterOf(lp).add(0, 1, 0), VenueSounds.CRANE, 1.0F, 1.0F);
		sl.scheduleTick(lp, this, 40);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(UPPER)) return;
		this.ensureUpper(state, level, pos);
		int c = state.getValue(CRANE);
		Vec3 front = frontPos(pos, state.getValue(FACING));
		if (c == 1) {
			boolean win = WIN.getOrDefault(key(level, pos), false);
			setBoth(level, pos, state, CRANE, 2);
			if (win) {
				drop(level, front, 1);
				Fx.sound(level, front, VenueSounds.COIN, 1.0F, 1.6F);
				Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, front.add(0, 0.5, 0), 10, 0.3, 0.3, 0.3, 0.0);
				Player p = level.getNearestPlayer(front.x, front.y, front.z, 6.0, false);
				if (p != null) Fx.overlay(p, "景品ゲット！");
			} else {
				Fx.sound(level, front, VenueSounds.BUZZER, 0.6F, 1.5F);
				Player p = level.getNearestPlayer(front.x, front.y, front.z, 6.0, false);
				if (p != null) Fx.overlay(p, "あー、惜しい！");
			}
			level.scheduleTick(pos, this, 24);
		} else if (c == 2) {
			setBoth(level, pos, state, CRANE, 0);
			WIN.remove(key(level, pos));
		}
	}

	private static Vec3 frontPos(BlockPos pos, Direction f) {
		return new Vec3(pos.getX() + 0.5 + f.getStepX() * 0.9, pos.getY() + 0.3, pos.getZ() + 0.5 + f.getStepZ() * 0.9);
	}

	private void drop(ServerLevel level, Vec3 at, int n) {
		for (int i = 0; i < n; i++) {
			ItemStack st = new ItemStack(PRIZES[level.getRandom().nextInt(PRIZES.length)]);
			ItemEntity ie = new ItemEntity(level, at.x, at.y, at.z, st);
			ie.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.1, 0.15, (level.getRandom().nextDouble() - 0.5) * 0.1);
			ie.setDefaultPickUpDelay();
			level.addFreshEntity(ie);
		}
	}

	@Override
	public void onPunch(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		BlockPos lp = lower(state, pos);
		BlockState ls = level.getBlockState(lp);
		if (!ls.is(this)) return;
		if (!SHAKE_CD.tryUse(key(level, lp), level.getServer().getTickCount())) return;
		Vec3 front = frontPos(lp, ls.getValue(FACING));
		drop(level, front, 1 + level.getRandom().nextInt(2));
		Fx.sound(level, front, VenueSounds.BUZZER, 1.5F, 1.0F);
		Fx.sound(level, front, VenueSounds.THUD, 1.0F, 1.2F);
		Fx.particles(level, ParticleTypes.CRIT, Vec3.atCenterOf(lp).add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0.2);
		Fx.overlay(player, "警告ブザー！ 筐体を揺らしている…");
		Fx.prank(level, PrankType.ARCADE_SHAKE, Vec3.atCenterOf(lp).add(0, 1, 0), player.getUUID(), null, 1.0F, "UFOキャッチャー");
		Fx.react(level, Vec3.atCenterOf(lp), NpcRole.ARCADE_STAFF, 24.0, Reaction.ANGRY, player);
	}
}
