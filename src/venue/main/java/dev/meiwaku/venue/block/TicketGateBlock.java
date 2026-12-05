package dev.meiwaku.venue.block;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import dev.meiwaku.venue.logic.SpamTracker;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.List;

/**
 * 改札。facing = 通る向き。通ると「ピッ」。しゃがみで通る・逆走・連続で引っかかると扉がバタンと閉じて TICKET_GATE_JAM、駅員が来る。
 * gate: 0=通れる / 1=ピッ（通過OK） / 2=閉じている。
 */
public class TicketGateBlock extends VenueBlock {
	public static final IntegerProperty GATE = IntegerProperty.create("gate", 0, 2);
	private static final Map<Direction, VoxelShape> JAMMED = Shapes.rotateHorizontal(Shapes.or(
		Block.box(0, 0, 2, 3, 16, 14), Block.box(13, 0, 2, 16, 16, 14), Block.box(0, 0, 6, 16, 24, 10)));
	private static final Cooldown<String> PASS_CD = new Cooldown<>(24);
	private static final Map<Long, SpamTracker> SNAGS = new HashMap<>();
	private static final Map<Long, Long> JAM_UNTIL = new HashMap<>();
	private static final int JAM_TICKS = 200;

	public TicketGateBlock(Properties props) {
		super(props, Shapes.or(Block.box(0, 0, 2, 3, 14, 14), Block.box(13, 0, 2, 16, 14, 14)));
		this.registerDefaultState(this.defaultBlockState().setValue(GATE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(GATE);
	}

	/** facing は「通る向き」なので、置く人が向いている向きをそのまま使う。 */
	@Override
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (state.getValue(GATE) == 2) return JAMMED.get(state.getValue(FACING));
		return this.shapes.get(state.getValue(FACING));
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean precise) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer p) || p.isSpectator() || state.getValue(GATE) == 2) return;
		Direction f = state.getValue(FACING);
		double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
		double dot = dx * f.getStepX() + dz * f.getStepZ();
		if (Math.hypot(dx, dz) < 0.03 || Math.abs(dot) < 0.02) return;
		long now = sl.getServer().getTickCount();
		if (!PASS_CD.tryUse(p.getUUID() + "@" + pos.asLong(), now)) return;
		Vec3 c = Vec3.atCenterOf(pos);
		boolean reverse = dot < 0, sneak = p.isShiftKeyDown();
		if (!reverse && !sneak) {
			Fx.sound(sl, c, VenueSounds.GATE_BEEP, 0.8F, 1.0F);
			sl.setBlock(pos, state.setValue(GATE, 1), 3);
			sl.scheduleTick(pos, this, 12);
			return;
		}
		Fx.sound(sl, c, VenueSounds.GATE_BEEP, 1.0F, 0.55F);
		Fx.overlay(p, reverse ? "ピンポーン！ 逆向きです" : "ピンポーン！ しゃがんで通れません");
		long key = key(level, pos);
		int n = SNAGS.computeIfAbsent(key, k -> new SpamTracker(240)).hit(now);
		if (n >= 3) {
			SNAGS.get(key).reset();
			JAM_UNTIL.put(key, now + JAM_TICKS);
			sl.scheduleTick(pos, this, 2);
			Fx.prank(sl, PrankType.TICKET_GATE_JAM, c, p.getUUID(), null, 1.0F, reverse ? "逆走" : "しゃがみ");
			Fx.react(sl, c, NpcRole.STATION_STAFF, 40.0, Reaction.SCOLD, p);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		long key = key(level, pos);
		long now = level.getServer().getTickCount();
		Long until = JAM_UNTIL.get(key);
		int g = state.getValue(GATE);
		if (g == 2) {
			if (until == null || now >= until) { JAM_UNTIL.remove(key); level.setBlock(pos, state.setValue(GATE, 0), 3); }
			else level.scheduleTick(pos, this, 10);
			return;
		}
		if (until != null && now < until) {
			// 中に人がいないときに閉じる（はさまらないように）
			List<Entity> inside = level.getEntities((Entity) null, new AABB(pos), e -> e.isAlive() && !e.isSpectator());
			if (inside.isEmpty()) {
				level.setBlock(pos, state.setValue(GATE, 2), 3);
				Fx.sound(level, Vec3.atCenterOf(pos), VenueSounds.GATE_SLAM, 1.5F, 1.0F);
				level.scheduleTick(pos, this, 10);
			} else {
				level.scheduleTick(pos, this, 2);
			}
			return;
		}
		if (g == 1) level.setBlock(pos, state.setValue(GATE, 0), 3);
	}

	public static void clear() { SNAGS.clear(); JAM_UNTIL.clear(); PASS_CD.clear(); }
}
