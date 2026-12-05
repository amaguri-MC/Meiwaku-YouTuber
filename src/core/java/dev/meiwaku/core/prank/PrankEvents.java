package dev.meiwaku.core.prank;

import dev.meiwaku.core.Meiwaku;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 撮れ高の出来事のバス（サーバースレッド専用）。
 * 出す側: props / npc / camera 担当が {@link #fire} を呼ぶ。
 * 聞く側: camera 担当（映っていれば録画にタグ）、npc 担当（周りの NPC を反応させる。type.reaction==true は無視）。
 */
public final class PrankEvents {
	public interface Listener { void on(PrankEvent e); }

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
	private static int depth;

	public static void register(Listener l) { LISTENERS.add(l); }

	public static void fire(PrankEvent e) {
		if (depth > 4) return; // 連鎖の暴走止め
		depth++;
		try {
			for (Listener l : LISTENERS) {
				try { l.on(e); } catch (RuntimeException ex) { Meiwaku.LOG.error("PrankEvents listener failed", ex); }
			}
		} finally {
			depth--;
		}
	}

	private PrankEvents() {}
}
