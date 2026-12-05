package dev.meiwaku.extra.block;

import dev.meiwaku.extra.ExtraSounds;
import dev.meiwaku.extra.Fx;
import dev.meiwaku.extra.service.AlarmService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 爆音目覚まし。右クリックでタイマー（10→30→60 秒）をセット。時間が来ると 5 秒間ジリリリ。殴ると止まる。 */
public class AlarmClockBlock extends Block {
	/** 0 = 未セット, 1 = 10 秒, 2 = 30 秒, 3 = 60 秒。 */
	public static final IntegerProperty PRESET = IntegerProperty.create("preset", 0, 3);
	public static final BooleanProperty RINGING = BooleanProperty.create("ringing");
	public static final int[] SECONDS = {0, 10, 30, 60};
	private static final VoxelShape SHAPE = Block.box(3, 0, 4, 13, 10, 12);

	public AlarmClockBlock(Properties props) {
		super(props);
		this.registerDefaultState(this.stateDefinition.any().setValue(PRESET, 0).setValue(RINGING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PRESET, RINGING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos b = pos.below();
		return level.getBlockState(b).isFaceSturdy(level, b, Direction.UP);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS_SERVER;
		if (state.getValue(RINGING)) {
			AlarmService.stop(sl, pos);
			return InteractionResult.SUCCESS_SERVER;
		}
		int next = state.getValue(PRESET) >= 3 ? 1 : state.getValue(PRESET) + 1;
		int secs = SECONDS[next];
		sl.setBlock(pos, state.setValue(PRESET, next), 3);
		AlarmService.arm(sl, pos, secs, player.getUUID());
		Fx.sound(sl, Vec3.atCenterOf(pos), ExtraSounds.MIC_ON, 0.8F, 0.6F + next * 0.25F);
		if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("目覚ましを " + secs + " 秒後にセットした"), true);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** 殴ると止まる（鳴っていなければタイマーも解除）。 */
	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!(level instanceof ServerLevel sl)) return;
		if (state.getValue(RINGING) || state.getValue(PRESET) > 0) {
			AlarmService.stop(sl, pos);
			Fx.sound(sl, Vec3.atCenterOf(pos), ExtraSounds.MIC_ON, 0.8F, 0.5F);
			if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("meiwaku.extra.alarm.stopped"), true);
		}
	}
}
