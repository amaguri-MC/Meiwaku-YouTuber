package dev.meiwaku.props.service;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.api.SeatApi;
import dev.meiwaku.props.ModBlocks;
import dev.meiwaku.props.ModEntities;
import dev.meiwaku.props.block.FurnitureBlock;
import dev.meiwaku.props.block.WhoopeeCushionBlock;
import dev.meiwaku.props.entity.SeatEntity;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;

/**
 * SeatApi の実装。見えない {@link SeatEntity} を座面に出して乗せる（降りたら消える）。
 * プレイヤーはタグ meiwaku:seats のブロックを素手で右クリックして座れる。
 */
public final class SeatService implements SeatApi {
	public static final SeatService INSTANCE = new SeatService();
	public static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, Meiwaku.id("seats"));

	/** 座れる面か（座面の上に物を載せられるか）。 */
	public static boolean isSeatSurface(BlockState s) {
		return seatHeight(s) >= 0.0;
	}

	/** 座面の高さ（ブロック単位）。座れなければ負。 */
	public static double seatHeight(BlockState s) {
		if (s.getBlock() instanceof FurnitureBlock fb) return fb.seatHeight();
		if (s.is(BlockTags.STAIRS)) {
			return s.hasProperty(StairBlock.HALF) && s.getValue(StairBlock.HALF) == Half.BOTTOM ? 0.5 : -1.0;
		}
		if (s.is(ModBlocks.WHOOPEE_CUSHION)) return s.getValue(WhoopeeCushionBlock.INFLATED) ? 0.2 : 0.1;
		return s.is(SEATS) ? 0.5 : -1.0;
	}

	@Override
	public boolean sit(ServerLevel level, BlockPos seat, Entity rider) {
		BlockState st = level.getBlockState(seat);
		double h = seatHeight(st);
		if (h < 0.0 || rider == null || rider.isPassenger() || this.isOccupied(level, seat)) return false;
		float yaw = rider.getYRot();
		if (st.hasProperty(FurnitureBlock.FACING)) {
			yaw = st.getValue(FurnitureBlock.FACING).toYRot();
		} else if (st.is(BlockTags.STAIRS) && st.hasProperty(StairBlock.FACING)) {
			yaw = st.getValue(StairBlock.FACING).getOpposite().toYRot();
		}
		SeatEntity e = new SeatEntity(ModEntities.SEAT, level);
		e.setPos(seat.getX() + 0.5, seat.getY() + h, seat.getZ() + 0.5);
		e.setYRot(yaw);
		level.addFreshEntity(e);
		if (!rider.startRiding(e, true, false)) {
			e.discard();
			return false;
		}
		rider.setYRot(yaw);
		if (rider instanceof LivingEntity le) le.setYHeadRot(yaw);
		// 座面と真上のブーブークッション
		for (BlockPos p : new BlockPos[] {seat, seat.above()}) {
			BlockState s = level.getBlockState(p);
			if (s.is(ModBlocks.WHOOPEE_CUSHION) && WhoopeeCushionBlock.trigger(level, p, s, rider)) break;
		}
		return true;
	}

	@Override
	public boolean isOccupied(ServerLevel level, BlockPos seat) {
		List<SeatEntity> seats = level.getEntitiesOfClass(SeatEntity.class, new AABB(seat), s -> !s.getPassengers().isEmpty());
		return !seats.isEmpty();
	}

	/** プレイヤーを座らせる。すでに誰かが座っていたらアクションバーで知らせる。 */
	public void sitPlayer(ServerLevel level, BlockPos seat, Player player) {
		if (!this.sit(level, seat, player) && this.isOccupied(level, seat) && player instanceof ServerPlayer sp) {
			sp.sendSystemMessage(Component.translatable("meiwaku.props.seat.occupied"), true);
		}
	}

	/** プレイヤーが素手で seats タグのブロック（家具以外＝階段・ブーブークッション等）を右クリックして座る。 */
	static void registerEvents() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || player.isSpectator()
				|| player.isPassenger() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			BlockState st = level.getBlockState(pos);
			if (!st.is(SEATS) || st.getBlock() instanceof FurnitureBlock || seatHeight(st) < 0.0) return InteractionResult.PASS;
			if (level.isClientSide()) return InteractionResult.SUCCESS;
			if (level instanceof ServerLevel sl) INSTANCE.sitPlayer(sl, pos, player);
			return InteractionResult.SUCCESS_SERVER;
		});
	}

	private SeatService() {}
}
