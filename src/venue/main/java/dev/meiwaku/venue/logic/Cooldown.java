package dev.meiwaku.venue.logic;

import java.util.HashMap;
import java.util.Map;

/** キーごとの「n tick に1回まで」（MC非依存）。 */
public final class Cooldown<K> {
	private final int ticks;
	private final Map<K, Long> last = new HashMap<>();

	public Cooldown(int ticks) { this.ticks = ticks; }

	/** 打てるなら true を返して記録する。 */
	public boolean tryUse(K key, long now) {
		Long l = last.get(key);
		if (l != null && now - l < ticks) return false;
		last.put(key, now);
		if (last.size() > 512) last.values().removeIf(t -> now - t > ticks);
		return true;
	}

	public void clear() { last.clear(); }
}
