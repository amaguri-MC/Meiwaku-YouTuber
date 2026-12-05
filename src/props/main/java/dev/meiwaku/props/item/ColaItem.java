package dev.meiwaku.props.item;

import dev.meiwaku.props.ModBlocks;
import dev.meiwaku.props.service.ColaService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * コーラ。地面（ブロック）を右クリックすると cola_bottle ブロックとして置ける。
 * 空中で右クリック（ブロックを狙っていないとき／スニーク中）で飲む。飲んで10秒以内にメントスを食べると人間ロケット。
 */
public class ColaItem extends Item {
	public ColaItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (ctx.isSecondaryUseActive()) return InteractionResult.PASS; // スニーク中は飲む
		BlockPlaceContext pc = new BlockPlaceContext(ctx);
		if (!pc.canPlace()) return InteractionResult.PASS;
		Level level = ctx.getLevel();
		BlockPos pos = pc.getClickedPos();
		BlockState place = ModBlocks.COLA_BOTTLE.defaultBlockState();
		if (!place.canSurvive(level, pos)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		level.setBlock(pos, place, 3);
		level.playSound(null, pos, SoundType.GLASS.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
		if (ctx.getPlayer() != null) ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack r = super.finishUsingItem(stack, level, entity);
		if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
			ColaService.onDrank(sp, sp.level().getServer().getTickCount());
		}
		return r;
	}
}
