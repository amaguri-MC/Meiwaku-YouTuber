package dev.meiwaku.props.block;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.service.PropsTicker;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** コピー機。右クリックで紙を大量に吐き出す（紙のアイテム実体が噴出、数秒で消える）。OFFICE_CHAOS。 */
public class CopyMachineBlock extends FurnitureBlock {
	private static final Map<Long, Long> LAST_USE = new HashMap<>();

	public CopyMachineBlock(Properties props) {
		super(props, Shapes.box(1.0 / 16, 0, 2.0 / 16, 15.0 / 16, 14.0 / 16, 14.0 / 16), -1.0);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		long now = sl.getGameTime();
		Long last = LAST_USE.get(pos.asLong());
		if (last != null && now - last < 30) return InteractionResult.SUCCESS_SERVER;
		LAST_USE.put(pos.asLong(), now);
		Direction f = state.getValue(FACING);
		Vec3 out = Vec3.atCenterOf(pos).add(f.getStepX() * 0.6, -0.1, f.getStepZ() * 0.6);
		RandomSource r = sl.getRandom();
		int n = 18 + r.nextInt(8);
		for (int i = 0; i < n; i++) {
			final int delay = i / 3;
			PropsTicker.later(sl, delay, () -> {
				ItemEntity ie = new ItemEntity(sl, out.x, out.y + 0.2, out.z, new ItemStack(Items.PAPER),
					f.getStepX() * 0.28 + (r.nextDouble() - 0.5) * 0.3, 0.2 + r.nextDouble() * 0.3, f.getStepZ() * 0.28 + (r.nextDouble() - 0.5) * 0.3);
				ie.setPickUpDelay(20);
				sl.addFreshEntity(ie);
				PropsTicker.expire(sl, ie, 80 + r.nextInt(60));
			});
		}
		Fx.sound(sl, out, ModSounds.PAPER, 1.0F, 0.9F + r.nextFloat() * 0.2F);
		Fx.particles(sl, ParticleTypes.CLOUD, out, 6, 0.3, 0.2, 0.3, 0.02);
		Fx.prank(sl, PrankType.OFFICE_CHAOS, out, player.getUUID(), null, 1.0F, "コピー機");
		return InteractionResult.SUCCESS_SERVER;
	}
}
