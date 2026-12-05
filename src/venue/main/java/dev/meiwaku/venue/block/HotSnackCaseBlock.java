package dev.meiwaku.venue.block;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueItems;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** ホットスナックのショーケース。右クリックでからあげ等をもらう。店員の前で勝手に取ると店員が怒る。 */
public class HotSnackCaseBlock extends VenueBlock {
	private static final Cooldown<UUID> CD = new Cooldown<>(10);

	public HotSnackCaseBlock(Properties props) {
		super(props, Block.box(0, 0, 3, 16, 14, 13));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		if (!CD.tryUse(player.getUUID(), sl.getServer().getTickCount())) return InteractionResult.SUCCESS_SERVER;
		boolean karaage = sl.getRandom().nextInt(3) != 0;
		ItemStack st = new ItemStack(karaage ? VenueItems.KARAAGE : VenueItems.NIKUMAN);
		if (!player.getInventory().add(st)) player.drop(st, false);
		Vec3 c = Vec3.atCenterOf(pos);
		Fx.sound(sl, c, VenueSounds.COIN, 0.6F, 1.4F);
		Fx.particles(sl, ParticleTypes.CLOUD, c.add(0, 0.3, 0), 4, 0.2, 0.1, 0.2, 0.02);
		// 店員の目の前で勝手に取ると怒られる
		Entity clerk = Fx.nearestNpc(sl, c, NpcRole.CONVENIENCE_CLERK, 8.0);
		if (clerk instanceof LivingEntity le && le.hasLineOfSight(player)) {
			Fx.react(sl, c, NpcRole.CONVENIENCE_CLERK, 8.0, Reaction.ANGRY, player);
			Fx.overlay(player, "店員「お客様、お会計がまだですよ！」");
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
