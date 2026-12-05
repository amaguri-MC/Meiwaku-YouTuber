package dev.meiwaku.venue.block;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.SpamTracker;
import dev.meiwaku.venue.service.CallService;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** テーブルの呼び出しボタン。ピンポーン → 近くのウェイターが歩いてくる。2秒以内の連打で CALL_BUTTON_SPAM、5回目でウェイターが怒る。 */
public class CallButtonBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 4, 12);
	private static final Map<Long, SpamTracker> SPAM = new HashMap<>();

	public CallButtonBlock(Properties props) { super(props); }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
		Vec3 c = Vec3.atCenterOf(pos);
		Fx.sound(sl, c, VenueSounds.DING_DONG, 1.2F, 1.0F);
		Fx.particles(sl, ParticleTypes.NOTE, c.add(0, 0.4, 0), 1, 0.1, 0.1, 0.1, 0.0);
		long now = sl.getServer().getTickCount();
		SpamTracker t = SPAM.computeIfAbsent(VenueBlock.key(sl, pos), k -> new SpamTracker(40));
		int streak = t.hit(now);
		CallService.request(sl, pos, player);
		if (streak == 2) Fx.prank(sl, PrankType.CALL_BUTTON_SPAM, c, player.getUUID(), null, 1.0F, "呼び出しボタン");
		if (streak >= 5) {
			Fx.react(sl, c, NpcRole.WAITER, 24.0, Reaction.ANGRY, player);
			t.reset();
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	public static void clear() { SPAM.clear(); }
}
