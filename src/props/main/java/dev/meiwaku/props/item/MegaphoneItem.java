package dev.meiwaku.props.item;

import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.service.PropsEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** 拡声器。右クリックして次のチャットを送ると、周囲にタイトル表示で大きく叫ぶ（MEGAPHONE）。 */
public class MegaphoneItem extends Item {
	public MegaphoneItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			PropsEvents.armMegaphone(sp, sl.getServer().getTickCount());
			sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.MEGAPHONE, SoundSource.PLAYERS, 1.5F, 1.0F);
			sp.sendSystemMessage(Component.translatable("meiwaku.props.megaphone.ready"), true);
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
