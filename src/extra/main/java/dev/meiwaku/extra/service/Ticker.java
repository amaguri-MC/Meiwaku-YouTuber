package dev.meiwaku.extra.service;

import dev.meiwaku.core.Meiwaku;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** 「n tick 後に実行」の小さな予約キュー（サーバースレッド専用）。放送のテロップ送りや目覚ましの鳴動に使う。 */
public final class Ticker {
	private record Task(long due, Runnable run) {}

	private static final List<Task> TASKS = new ArrayList<>();

	public static void later(MinecraftServer server, int delayTicks, Runnable run) {
		TASKS.add(new Task(server.getTickCount() + Math.max(0, delayTicks), run));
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
			try { r.run(); } catch (RuntimeException ex) { Meiwaku.LOG.error("extra task failed", ex); }
		}
	}

	static void clear() { TASKS.clear(); }

	private Ticker() {}
}
