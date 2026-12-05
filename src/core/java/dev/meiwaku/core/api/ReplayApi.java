package dev.meiwaku.core.api;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** replay 担当が実装して {@link #set} する。channel 担当（アップロード前の確認・アップ後の視聴）が呼ぶ。 */
public interface ReplayApi {
	/** 流れるコメント。tick は動画の先頭（clips を順につないだ通し）からの tick。color は 0xRRGGBB。 */
	record TimedComment(int tick, String text, int color) {}

	/**
	 * 視聴の依頼。views は画面に出す再生数（確認再生なら -1）。
	 * clips は {@link dev.meiwaku.core.replay.RecordingStore} の ID を順に。
	 */
	record WatchRequest(String title, long views, List<UUID> clips, List<TimedComment> comments) {}

	/** player に視聴させる（サーバー側から呼ぶ）。 */
	void watch(ServerPlayer player, WatchRequest request);

	/** 視聴中なら止める。 */
	void stop(ServerPlayer player);

	Holder HOLDER = new Holder();

	static ReplayApi get() { return HOLDER.value; }
	static void set(ReplayApi api) { HOLDER.value = api; }

	final class Holder { private ReplayApi value; private Holder() {} }
}
