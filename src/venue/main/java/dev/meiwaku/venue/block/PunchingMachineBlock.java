package dev.meiwaku.venue.block;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.venue.Fx;
import dev.meiwaku.venue.VenueSounds;
import dev.meiwaku.venue.logic.Cooldown;
import dev.meiwaku.venue.logic.PunchScore;
import dev.meiwaku.venue.service.PopText;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** パンチングマシン。殴った強さ（落下中・走り攻撃でボーナス）を頭上に表示。最高記録を更新すると PUNCH_RECORD。 */
public class PunchingMachineBlock extends VenueBlock implements Punchable {
	private static final Cooldown<java.util.UUID> CD = new Cooldown<>(8);
	private static final Map<Long, Integer> BEST = new HashMap<>();

	public PunchingMachineBlock(Properties props) {
		super(props, Block.box(1, 0, 1, 15, 16, 15));
	}

	@Override
	public void onPunch(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer p) {
		if (!CD.tryUse(p.getUUID(), level.getServer().getTickCount())) return;
		double charge = p.getAttackStrengthScale(0.5F);
		double weapon = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
		int score = PunchScore.score(charge, p.isSprinting(), p.fallDistance, weapon, level.getRandom().nextInt(100));
		p.resetAttackStrengthTicker();
		long key = key(level, pos);
		int best = BEST.getOrDefault(key, PunchScore.HOUSE_RECORD);
		boolean record = score > best;
		if (record) BEST.put(key, score);
		Vec3 c = Vec3.atCenterOf(pos);
		Fx.sound(level, c, VenueSounds.PUNCH, 1.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		Fx.particles(level, ParticleTypes.CRIT, c.add(0, 0.3, 0), 14, 0.3, 0.4, 0.3, 0.3);
		PopText.show(level, c.add(0, 1.3, 0), (record ? "§e§l新記録！ " : "§f§l") + score + "点", 80);
		Fx.overlay(p, "パンチ " + score + "点（最高 " + Math.max(best, score) + "点）");
		if (record) {
			Fx.particles(level, ParticleTypes.FIREWORK, c.add(0, 1.5, 0), 25, 0.4, 0.6, 0.4, 0.15);
			Fx.prank(level, PrankType.PUNCH_RECORD, c, p.getUUID(), null, 1.0F, score + "点");
		}
	}

	public static void clear() { BEST.clear(); CD.clear(); }
}
