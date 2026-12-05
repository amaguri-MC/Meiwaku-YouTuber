package dev.meiwaku.replay.client;

import dev.meiwaku.core.replay.Recording;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 録画のブロック変化をクライアントの世界にだけ当てる。
 * - 開始時: 各位置の「最初の変化の oldState」を当てる（チャンクが読めてから）。当てる直前の本物の状態を originals に控える。
 * - 再生中: 時刻どおり newState を当てる。チャンクが未読込なら保留して読めてから。
 * - 終了時（クリップ切替も）: originals へ戻す。
 */
final class BlockReplayer {
	/** setBlock の flags。UPDATE_CLIENTS(2) | UPDATE_KNOWN_SHAPE(16) | UPDATE_NEIGHBORS(1)。サーバーのブロック更新パケットと同じ 19。 */
	private static final int FLAGS = 19;
	/** 1 tick に処理する初期化の最大数。 */
	private static final int INIT_BUDGET = 3000;

	private ClientLevel level;
	private final Map<Long, BlockState> originals = new HashMap<>();
	private final Map<Long, BlockState> pendingInit = new LinkedHashMap<>();
	private final List<Recording.BlockChange> deferred = new ArrayList<>();
	private final Map<String, BlockState> cache = new HashMap<>();
	private List<Recording.BlockChange> changes = List.of();
	private int cursor;

	/** クリップの再生開始。前のクリップの分は先に元へ戻す。 */
	void begin(ClientLevel lv, Recording r) {
		restoreAll(lv);
		level = lv;
		List<Recording.BlockChange> sorted = new ArrayList<>(r.blocks);
		sorted.sort((a, b) -> Integer.compare(a.tick(), b.tick())); // 安定ソート（同 tick は記録順）
		changes = sorted;
		cursor = 0;
		for (Recording.BlockChange c : sorted) {
			long key = BlockPos.asLong(c.x(), c.y(), c.z());
			if (pendingInit.containsKey(key)) continue;
			BlockState old = state(c.oldState());
			if (old != null) pendingInit.put(key, old);
		}
	}

	/** upToTick までの変化を当てる。 */
	void update(ClientLevel lv, int upToTick) {
		if (level == null) return;
		if (lv != level) { // ディメンションが替わった。古いレベルの状態は捨てる
			originals.clear();
			pendingInit.clear();
			deferred.clear();
			changes = List.of();
			level = lv;
			return;
		}
		// 初期状態（oldState）を当てる
		int budget = INIT_BUDGET;
		Iterator<Map.Entry<Long, BlockState>> it = pendingInit.entrySet().iterator();
		while (it.hasNext() && budget > 0) {
			Map.Entry<Long, BlockState> en = it.next();
			BlockPos pos = BlockPos.of(en.getKey());
			if (!loaded(pos)) continue;
			init(pos, en.getKey(), en.getValue());
			it.remove();
			budget--;
		}
		// 保留していた変化
		if (!deferred.isEmpty()) {
			Iterator<Recording.BlockChange> di = deferred.iterator();
			while (di.hasNext()) {
				Recording.BlockChange c = di.next();
				if (loaded(new BlockPos(c.x(), c.y(), c.z())) && apply(c)) di.remove();
			}
		}
		// 時刻が来た変化
		while (cursor < changes.size() && changes.get(cursor).tick() <= upToTick) {
			Recording.BlockChange c = changes.get(cursor++);
			if (!apply(c)) deferred.add(c);
		}
	}

	/** 当てた変化を全部元へ戻す（読み込まれていないチャンクは諦める）。lv が null なら状態を捨てるだけ。 */
	void restoreAll(ClientLevel lv) {
		if (lv != null && lv == level) {
			for (Map.Entry<Long, BlockState> en : originals.entrySet()) {
				BlockPos pos = BlockPos.of(en.getKey());
				if (!loaded(pos)) continue;
				if (lv.getBlockState(pos) != en.getValue()) lv.setBlock(pos, en.getValue(), FLAGS);
			}
		}
		originals.clear();
		pendingInit.clear();
		deferred.clear();
		changes = List.of();
		cursor = 0;
	}

	/** newState を当てる。チャンク未読込なら false（保留）。 */
	private boolean apply(Recording.BlockChange c) {
		BlockPos pos = new BlockPos(c.x(), c.y(), c.z());
		if (!loaded(pos)) return false;
		BlockState ns = state(c.newState());
		if (ns == null) return true;
		long key = pos.asLong();
		BlockState old = pendingInit.remove(key);
		if (old != null) init(pos, key, old);
		else if (!originals.containsKey(key)) originals.put(key, level.getBlockState(pos));
		if (level.getBlockState(pos) != ns) level.setBlock(pos, ns, FLAGS);
		return true;
	}

	private void init(BlockPos pos, long key, BlockState old) {
		originals.putIfAbsent(key, level.getBlockState(pos));
		if (level.getBlockState(pos) != old) level.setBlock(pos, old, FLAGS);
	}

	private boolean loaded(BlockPos pos) {
		return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && !level.isOutsideBuildHeight(pos);
	}

	private BlockState state(String s) {
		BlockState st = cache.get(s);
		if (st == null && !cache.containsKey(s)) {
			st = ReplayBlocks.parse(s);
			cache.put(s, st);
		}
		return st;
	}
}
