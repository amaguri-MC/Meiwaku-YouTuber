package dev.meiwaku.venue.block;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueItems;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** ドリンクバー。右クリックでコップの飲み物、しゃがみ右クリックで「全部混ぜ」→ 謎ドリンク（DRINK_BAR_MIX）。 */
public class DrinkBarBlock extends VenueBlock {
	private static final Cooldown<UUID> CD = new Cooldown<>(10);

	public DrinkBarBlock(Properties props) {
		super(props, Block.box(0, 0, 2, 16, 16, 14));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		if (!CD.tryUse(player.getUUID(), sl.getServer().getTickCount())) return InteractionResult.SUCCESS_SERVER;
		Vec3 c = Vec3.atCenterOf(pos);
		boolean mix = player.isSecondaryUseActive();
		ItemStack st = new ItemStack(mix ? VenueItems.MYSTERY_DRINK : VenueItems.DRINK_CUP);
		if (!player.getInventory().add(st)) player.drop(st, false);
		Fx.sound(sl, c, VenueSounds.POUR, 1.0F, mix ? 0.7F : 1.1F);
		Fx.particles(sl, ParticleTypes.SPLASH, c.add(0, 0.2, 0), mix ? 24 : 8, 0.25, 0.2, 0.25, 0.1);
		if (mix) {
			Fx.overlay(player, "全部混ぜた！ 謎ドリンクの完成");
			Fx.prank(sl, PrankType.DRINK_BAR_MIX, c, player.getUUID(), null, 1.0F, "謎ドリンク");
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
