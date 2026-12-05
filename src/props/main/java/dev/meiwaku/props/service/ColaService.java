package dev.meiwaku.props.service;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.props.Fx;
import dev.meiwaku.props.ModBlocks;
import dev.meiwaku.props.ModSounds;
import dev.meiwaku.props.block.ColaBottleBlock;
import dev.meiwaku.props.block.ProductShelfBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** メントス＋コーラ: 置いたボトルの大噴射（COLA_GEYSER）と、飲む＋食べるの人間ロケット（COLA_ROCKET）。 */
public final class ColaService {
	private static final int COLA_COLOR = 0x6B3A1A;
	private static final int GEYSER_TICKS = 40;
	private static final int ROCKET_TICKS = 70;
	private static final int COMBO_WINDOW = 200; // 10秒

	private record Geyser(ServerLevel level, BlockPos pos, UUID actor, int[] left) {}

	private static final Map<Long, UUID> ACTORS = new HashMap<>();
	private static final List<Geyser> GEYSERS = new ArrayList<>();
	private static final Map<UUID, Integer> LAST_COLA = new HashMap<>();
	private static final Map<UUID, Integer> LAST_MENTOS = new HashMap<>();
	private static final Map<UUID, Integer> ROCKETS = new HashMap<>();

	// ---------------------------------------------------------------- ボトル
	public static void addMentos(ServerLevel level, BlockPos pos, UUID actor) {
		BlockState s = level.getBlockState(pos);
		if (!s.is(ModBlocks.COLA_BOTTLE) || s.getValue(ColaBottleBlock.PHASE) != 0) return;
		level.setBlock(pos, s.setValue(ColaBottleBlock.PHASE, 1), 3);
		level.scheduleTick(pos, s.getBlock(), ColaBottleBlock.FOAM_TICKS);
		if (actor != null) ACTORS.put(pos.asLong(), actor);
		Fx.sound(level, Vec3.atCenterOf(pos), ModSounds.FIZZ, 1.0F, 1.0F);
	}

	/** 泡立ち終わり → 大噴射開始。 */
	public static void burst(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!s.is(ModBlocks.COLA_BOTTLE) || s.getValue(ColaBottleBlock.PHASE) != 1) return;
		level.setBlock(pos, s.setValue(ColaBottleBlock.PHASE, 2), 3);
		UUID actor = ACTORS.remove(pos.asLong());
		if (actor == null) actor = Fx.nearestActor(level, Vec3.atCenterOf(pos), 24.0);
		Vec3 c = Vec3.atBottomCenterOf(pos);
		GEYSERS.add(new Geyser(level, pos.immutable(), actor, new int[] {GEYSER_TICKS}));
		Fx.sound(level, c, ModSounds.GEYSER, 1.5F, 1.0F);
		// 周囲を押し上げ・ノックバック
		LivingEntity firstVictim = null;
		for (Entity e : level.getEntities((Entity) null, new AABB(pos).inflate(4.0, 1.5, 4.0), x -> x.isAlive())) {
			Vec3 d = e.position().subtract(c);
			Vec3 h = new Vec3(d.x, 0.0, d.z);
			Vec3 away = h.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, 0.0) : h.normalize().scale(0.45);
			e.setDeltaMovement(away.x, 0.65, away.z);
			e.hurtMarked = true;
			if (firstVictim == null && e instanceof LivingEntity le && !(le instanceof ServerPlayer)) firstVictim = le;
		}
		// 近くの商品棚が崩壊
		int shelves = 0;
		for (double[] o : new double[][] {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {-2, -2}, {2, -2}, {-2, 2}}) {
			shelves += ProductShelfBlock.collapseNear(level, c.add(o[0], 0.5, o[1]), actor, 1.5F) > 0 ? 1 : 0;
			if (shelves > 0) break;
		}
		Fx.prank(level, PrankType.COLA_GEYSER, c.add(0, 1, 0), actor, firstVictim, 1.0F + (shelves > 0 ? 0.5F : 0.0F), "コーラ");
	}

	// ---------------------------------------------------------------- 飲む・食べる
	public static void onDrank(ServerPlayer p, int now) {
		LAST_COLA.put(p.getUUID(), now);
		check(p, LAST_MENTOS, now);
	}

	public static void onAte(ServerPlayer p, int now) {
		LAST_MENTOS.put(p.getUUID(), now);
		check(p, LAST_COLA, now);
	}

	private static void check(ServerPlayer p, Map<UUID, Integer> other, int now) {
		Integer t = other.get(p.getUUID());
		if (t == null || now - t > COMBO_WINDOW || ROCKETS.containsKey(p.getUUID())) return;
		other.remove(p.getUUID());
		ROCKETS.put(p.getUUID(), ROCKET_TICKS);
		ServerLevel level = p.level();
		p.sendSystemMessage(Component.translatable("meiwaku.props.rocket"), true);
		Fx.sound(level, p.position(), ModSounds.GEYSER, 1.2F, 1.2F);
		Fx.prank(level, PrankType.COLA_ROCKET, p.position(), p.getUUID(), null, 1.0F, "コーラ");
	}

	// ---------------------------------------------------------------- tick
	static void tick(MinecraftServer server) {
		for (Iterator<Geyser> it = GEYSERS.iterator(); it.hasNext();) {
			Geyser g = it.next();
			if (--g.left[0] < 0) { it.remove(); continue; }
			tickGeyser(g);
		}
		if (ROCKETS.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Integer>> it = ROCKETS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Integer> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null || !p.isAlive()) { it.remove(); continue; }
			int left = en.getValue() - 1;
			if (left < 0) {
				it.remove();
				p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0)); // 着地はふんわり
				continue;
			}
			en.setValue(left);
			double prog = 1.0 - (double) left / ROCKET_TICKS;
			double vy = 0.95 - 0.4 * prog;
			Vec3 look = p.getLookAngle();
			p.setDeltaMovement(look.x * 0.07, vy, look.z * 0.07);
			p.hurtMarked = true;
			p.fallDistance = 0.0;
			ServerLevel lv = p.level();
			Vec3 f = p.position();
			lv.sendParticles(new DustParticleOptions(COLA_COLOR, 1.8F), f.x, f.y + 0.1, f.z, 14, 0.25, 0.1, 0.25, 0.0);
			lv.sendParticles(ParticleTypes.SPLASH, f.x, f.y, f.z, 8, 0.25, 0.1, 0.25, 0.1);
			lv.sendParticles(ParticleTypes.CLOUD, f.x, f.y, f.z, 3, 0.2, 0.0, 0.2, 0.05);
			if (left % 6 == 0) Fx.sound(lv, f, ModSounds.JET, 0.9F, 1.1F);
		}
	}

	private static void tickGeyser(Geyser g) {
		ServerLevel lv = g.level;
		Vec3 c = Vec3.atBottomCenterOf(g.pos);
		DustParticleOptions dust = new DustParticleOptions(COLA_COLOR, 2.2F);
		for (int k = 0; k < 10; k++) {
			double y = c.y + 0.9 + k * 0.9;
			lv.sendParticles(dust, c.x, y, c.z, 3, 0.2 + k * 0.03, 0.3, 0.2 + k * 0.03, 0.0);
			if (k % 2 == 0) lv.sendParticles(ParticleTypes.SPLASH, c.x, y, c.z, 4, 0.3, 0.3, 0.3, 0.15);
		}
		lv.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 9.5, c.z, 6, 0.5, 0.2, 0.5, 0.02);
		AABB col = new AABB(c.x - 1.6, c.y, c.z - 1.6, c.x + 1.6, c.y + 10.0, c.z + 1.6);
		for (Entity e : lv.getEntities((Entity) null, col, x -> x.isAlive())) {
			Vec3 v = e.getDeltaMovement();
			e.setDeltaMovement(v.x * 0.85, Math.min(0.85, v.y + 0.32), v.z * 0.85);
			e.hurtMarked = true;
			if (e instanceof LivingEntity le) {
				le.clearFire();
				if (g.left[0] % 4 == 0) lv.sendParticles(ParticleTypes.FALLING_WATER, le.getX(), le.getY() + le.getBbHeight(), le.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
			}
		}
	}

	static void clear() {
		ACTORS.clear(); GEYSERS.clear(); LAST_COLA.clear(); LAST_MENTOS.clear(); ROCKETS.clear();
	}

	private ColaService() {}
}
