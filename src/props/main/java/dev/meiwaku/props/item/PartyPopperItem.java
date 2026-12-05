package dev.meiwaku.props.item;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** クラッカー。右クリックで紙吹雪（色とりどりの粒子）。1回使い切り。 */
public class PartyPopperItem extends Item {
	private static final int[] COLORS = {0xFF4D6D, 0xFFD23F, 0x3FA7FF, 0x3FE08A, 0xB06BFF, 0xFF8A3F, 0xFFFFFF};

	public PartyPopperItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (level instanceof ServerLevel sl) {
			Vec3 look = player.getLookAngle();
			Vec3 at = player.getEyePosition().add(look.scale(0.9));
			RandomSource r = sl.getRandom();
			for (int i = 0; i < 48; i++) {
				// count=0 のとき (dx,dy,dz)*speed が速度になる
				double sp = 0.25 + r.nextDouble() * 0.5;
				Vec3 d = look.add((r.nextDouble() - 0.5) * 0.9, (r.nextDouble() - 0.3) * 0.7, (r.nextDouble() - 0.5) * 0.9);
				sl.sendParticles(new DustParticleOptions(COLORS[r.nextInt(COLORS.length)], 1.0F + r.nextFloat() * 0.6F),
					at.x, at.y, at.z, 0, d.x, d.y, d.z, sp);
			}
			Fx.particles(sl, ParticleTypes.FIREWORK, at, 10, 0.1, 0.1, 0.1, 0.25);
			sl.playSound(null, at.x, at.y, at.z, ModSounds.POPPER, SoundSource.PLAYERS, 1.2F, 0.95F + r.nextFloat() * 0.1F);
			Fx.prank(sl, PrankType.CONFETTI, player.position(), player.getUUID());
			player.getItemInHand(hand).consume(1, player);
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
