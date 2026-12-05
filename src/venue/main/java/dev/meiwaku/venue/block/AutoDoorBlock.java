package dev.meiwaku.venue.block;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.SpamTracker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 自動ドア（2段のガラス戸）。近づくと開いて入店音「ピロリロリン」。開け閉めを10回繰り返すと AUTO_DOOR_SPAM、近くの店員が怒る。
 * facing = 使う人が立つ側（外側）。下側だけ置けば上半分は自動で生える。
 */
public class AutoDoorBlock extends TallBlock {
	public static final BooleanProperty OPEN = BooleanProperty.create("open");
	private static final VoxelShape CLOSED = Block.box(0, 0, 6, 16, 16, 10);
	private static final VoxelShape OPENED = Block.box(0, 0, 6, 3, 16, 10);
	private static final Map<net.minecraft.core.Direction, VoxelShape> OPEN_SHAPES = net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(OPENED);
	private static final int POLL = 3;
	private static final int CLOSE_DELAY = 18;
	private static final int SPAM_CYCLES = 10;

	private static final Map<Long, Integer> EMPTY_TICKS = new HashMap<>();
	private static final Map<Long, SpamTracker> SPAM = new HashMap<>();

	public AutoDoorBlock(Properties props) {
		super(props, CLOSED);
		this.registerDefaultState(this.defaultBlockState().setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (state.getValue(OPEN)) return OPEN_SHAPES.get(state.getValue(FACING));
		return this.shapes.get(state.getValue(FACING));
	}

	@Override
	protected void onLowerPlaced(BlockState state, Level level, BlockPos pos) {
		if (level instanceof ServerLevel sl) sl.scheduleTick(pos, this, POLL);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(UPPER)) return;
		this.ensureUpper(state, level, pos);
		AABB zone = new AABB(pos).inflate(1.7, 0.0, 1.7).expandTowards(0.0, 1.0, 0.0);
		List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, zone,
			e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand));
		long key = key(level, pos);
		boolean open = state.getValue(OPEN);
		if (!near.isEmpty()) {
			EMPTY_TICKS.remove(key);
			if (!open) {
				setBoth(level, pos, state, OPEN, true);
				Fx.sound(level, Vec3.atCenterOf(pos), VenueSounds.DOOR_CHIME, 1.0F, 1.0F);
				Player p = null;
				for (LivingEntity e : near) if (e instanceof Player pl) { p = pl; break; }
				if (p != null) countCycle(level, pos, key, p);
			}
		} else if (open) {
			int n = EMPTY_TICKS.merge(key, POLL, Integer::sum);
			if (n >= CLOSE_DELAY) {
				EMPTY_TICKS.remove(key);
				setBoth(level, pos, state, OPEN, false);
			}
		}
		level.scheduleTick(pos, this, POLL);
	}

	/** 開け閉めの回数。10回で AUTO_DOOR_SPAM（店員が怒る）。 */
	private void countCycle(ServerLevel level, BlockPos pos, long key, Player p) {
		long now = level.getServer().getTickCount();
		SpamTracker t = SPAM.computeIfAbsent(key, k -> new SpamTracker(160));
		if (t.hit(now) >= SPAM_CYCLES) {
			t.reset();
			Vec3 c = Vec3.atCenterOf(pos);
			Fx.prank(level, PrankType.AUTO_DOOR_SPAM, c, p.getUUID(), null, 1.0F, "自動ドア");
			Fx.react(level, c, NpcRole.CONVENIENCE_CLERK, 24.0, Reaction.ANGRY, p);
		}
	}

	public static void clear() { EMPTY_TICKS.clear(); SPAM.clear(); }
}
