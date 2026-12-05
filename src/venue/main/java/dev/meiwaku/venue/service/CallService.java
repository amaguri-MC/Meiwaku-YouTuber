package dev.meiwaku.venue.service;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.venue.Fx;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 呼び出しボタン: 近くの WAITER が歩いてきて「ご注文お決まりですか？」。 */
public final class CallService {
	private static final class Call {
		final ServerLevel level; final BlockPos pos; final Mob waiter; long deadline; boolean said;
		Call(ServerLevel level, BlockPos pos, Mob waiter, long deadline) { this.level = level; this.pos = pos; this.waiter = waiter; this.deadline = deadline; }
	}

	private static final List<Call> CALLS = new ArrayList<>();

	public static void request(ServerLevel level, BlockPos pos, Player player) {
		Vec3 c = Vec3.atCenterOf(pos);
		Entity w = Fx.nearestNpc(level, c, NpcRole.WAITER, 40.0);
		if (!(w instanceof Mob mob)) return;
		for (Call k : CALLS) if (k.waiter == mob && k.pos.equals(pos)) return;
		CALLS.add(new Call(level, pos.immutable(), mob, level.getServer().getTickCount() + 600));
		mob.getNavigation().moveTo(c.x, pos.getY(), c.z, 1.1);
	}

	static void tick(MinecraftServer server) {
		if (CALLS.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Call> it = CALLS.iterator(); it.hasNext();) {
			Call k = it.next();
			if (now > k.deadline || k.waiter.isRemoved()) { it.remove(); continue; }
			double d2 = k.waiter.distanceToSqr(k.pos.getX() + 0.5, k.pos.getY(), k.pos.getZ() + 0.5);
			if (d2 <= 6.0) {
				for (ServerPlayer p : k.level.players()) {
					if (p.distanceToSqr(k.waiter) <= 16.0 * 16.0) p.sendSystemMessage(Component.literal("<ウェイター> ご注文お決まりですか？"));
				}
				it.remove();
			} else if (now % 40 == 0) {
				k.waiter.getNavigation().moveTo(k.pos.getX() + 0.5, k.pos.getY(), k.pos.getZ() + 0.5, 1.1);
			}
		}
	}

	static void clear() { CALLS.clear(); }

	private CallService() {}
}
