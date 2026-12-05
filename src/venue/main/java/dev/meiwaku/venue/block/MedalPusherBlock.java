package dev.meiwaku.venue.block;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueItems;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** メダルゲームのプッシャー。右クリックでメダル投入（持っていれば1枚使う）。殴るとメダルが大量に噴き出す（MEDAL_SPILL）。 */
public class MedalPusherBlock extends VenueBlock implements Punchable {
	private static final Cooldown<Long> SPILL_CD = new Cooldown<>(100);
	private static final Map<Long, Integer> STOCK = new HashMap<>();

	public MedalPusherBlock(Properties props) {
		super(props, Block.box(0, 0, 0, 16, 14, 16));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		ItemStack held = player.getMainHandItem();
		if (held.is(VenueItems.MEDAL) && !player.getAbilities().instabuild) held.shrink(1);
		long key = key(sl, pos);
		STOCK.merge(key, 1, Integer::sum);
		Vec3 c = Vec3.atCenterOf(pos);
		Fx.sound(sl, c, VenueSounds.COIN, 1.0F, 1.0F + sl.getRandom().nextFloat() * 0.3F);
		Fx.sound(sl, c, VenueSounds.MEDALS, 0.5F, 1.4F);
		if (sl.getRandom().nextInt(100) < 12) {
			emit(sl, c, state.getValue(FACING), 2 + sl.getRandom().nextInt(4), 0.12);
			Fx.overlay(player, "チャリーン！ メダルが出てきた");
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void onPunch(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer p) {
		long key = key(level, pos);
		if (!SPILL_CD.tryUse(key, level.getServer().getTickCount())) return;
		int stock = STOCK.getOrDefault(key, 0);
		int count = Math.min(64, 24 + stock * 2);
		STOCK.put(key, 0);
		Vec3 c = Vec3.atCenterOf(pos);
		emit(level, c, state.getValue(FACING), count, 0.35);
		Fx.sound(level, c, VenueSounds.MEDALS, 2.0F, 1.0F);
		Fx.particles(level, ParticleTypes.CRIT, c.add(0, 0.5, 0), 20, 0.4, 0.3, 0.4, 0.25);
		Fx.overlay(p, "メダルが大量に噴き出した！");
		Fx.prank(level, PrankType.MEDAL_SPILL, c, p.getUUID(), null, 1.0F + count / 40.0F, count + "枚");
	}

	/** メダルをアイテム実体として手前に噴き出す。 */
	private void emit(ServerLevel level, Vec3 c, Direction front, int n, double power) {
		for (int i = 0; i < n; i++) {
			ItemEntity ie = new ItemEntity(level, c.x + front.getStepX() * 0.6, c.y + 0.6, c.z + front.getStepZ() * 0.6, new ItemStack(VenueItems.MEDAL));
			double r = level.getRandom().nextDouble();
			ie.setDeltaMovement(front.getStepX() * power * (0.5 + r) + (level.getRandom().nextDouble() - 0.5) * power,
				0.15 + level.getRandom().nextDouble() * power, front.getStepZ() * power * (0.5 + r) + (level.getRandom().nextDouble() - 0.5) * power);
			ie.setPickUpDelay(15);
			level.addFreshEntity(ie);
		}
	}

	public static void clear() { STOCK.clear(); SPILL_CD.clear(); }
}
