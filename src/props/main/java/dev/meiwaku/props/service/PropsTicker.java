package dev.meiwaku.props.service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** 「n tick 後に実行」の小さな予約キュー（サーバースレッド専用）。商品の消滅やドミノ崩壊の遅延に使う。 */
public final class PropsTicker {
	private record Task(long due, Runnable run) {}

	private static final List<Task> TASKS = new ArrayList<>();

	public static void later(ServerLevel level, int delayTicks, Runnable run) {
		TASKS.add(new Task(level.getServer().getTickCount() + Math.max(0, delayTicks), run));
	}

	/** 実体を n tick 後に消す（ぶちまけた商品の演出用）。 */
	public static void expire(ServerLevel level, Entity e, int ticks) {
		later(level, ticks, () -> { if (!e.isRemoved()) e.discard(); });
	}

	static void tick(MinecraftServer server) {
		if (TASKS.isEmpty()) return;
		long now = server.getTickCount();
		List<Runnable> due = new ArrayList<>();
		for (Iterator<Task> it = TASKS.iterator(); it.hasNext();) {
			Task t = it.next();
			if (t.due <= now) { due.add(t.run); it.remove(); }
		}
		for (Runnable r : due) {
			try { r.run(); } catch (RuntimeException ex) { dev.meiwaku.core.Meiwaku.LOG.error("props task failed", ex); }
		}
	}

	static void clear() { TASKS.clear(); }

	private PropsTicker() {}
}
