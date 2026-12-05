package dev.meiwaku.props.item;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** エアホーン。右クリックで爆音（周囲の NPC が驚く＝npc 担当が AIRHORN イベントで反応）。 */
public class AirHornItem extends Item {
	public AirHornItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) return InteractionResult.FAIL;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (level instanceof ServerLevel sl) {
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 40);
			Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.8));
			sl.playSound(null, at.x, at.y, at.z, ModSounds.AIRHORN, SoundSource.PLAYERS, 4.0F, 0.95F + sl.getRandom().nextFloat() * 0.1F);
			Fx.particles(sl, ParticleTypes.NOTE, at, 10, 0.5, 0.4, 0.5, 1.0);
			Fx.particles(sl, ParticleTypes.CLOUD, at, 6, 0.2, 0.2, 0.2, 0.08);
			Fx.prank(sl, PrankType.AIRHORN, player.position(), player.getUUID());
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
