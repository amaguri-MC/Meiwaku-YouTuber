package dev.meiwaku.channel.logic;

import dev.meiwaku.core.prank.PrankType;
import java.util.ArrayList;
import java.util.List;

/**
 * 視聴者コメントの生成（MC非依存・決定的）。
 * タグの tick にあわせた時刻付きコメント（出来事の 0〜3 秒後に www 系を集中）、汎用、炎上系、バズ系を混ぜる。
 */
public final class CommentGenerator {
	public static final int MAX_COMMENTS = 80;
	public static final int WHITE = 0xFFFFFF, RED = 0xFF6B6B, YELLOW = 0xFFD23F, CYAN = 0x6BE6FF, PINK = 0xFF8AD8;

	/**
	 * 1 件のコメント。tick は動画先頭からの tick（流れる位置）、appearAge は動画アップから何 tick 後に書き込まれるか。
	 */
	public record Comment(String name, String text, int tick, int appearAge, int color) {}

	/**
	 * @param tags         通し時間軸のタグ
	 * @param durationTicks 動画の長さ
	 * @param finalViews   最終再生数（コメント数の目安）
	 * @param buzz         バズったか
	 * @param flame        この動画の炎上度の増加分（VideoScoring.Result.flameGain）
	 * @param goodRate     高評価率 0..1
	 * @param talkRatio    トークの割合 0..1
	 * @param score        撮れ高
	 * @param repeated     使い回しネタが多いか（「またこれか」を混ぜる）
	 */
	public record Input(List<VideoScoring.Tag> tags, int durationTicks, long finalViews, boolean buzz, double flame,
			double goodRate, double talkRatio, double score, boolean repeated, long subscribers, long seed) {}

	private static final String[] NAME_HEAD = {
		"ゆうた", "ぷりん", "マイクラ民", "通りすがりの", "名無しの", "ねこ好き", "コーラ大好き", "ポテチ", "夜更かし",
		"日曜日の", "もちもち", "ゲーム好き", "はらぺこ", "たけのこ", "さんま", "ひよこ", "おにぎり", "ののか",
		"かいと", "みかん", "とうふ", "うさぎ", "ちくわ", "ぱんだ", "ラーメン", "ふわふわ", "ごろごろ", "ぽんた"};
	private static final String[] NAME_TAIL = {
		"さん", "くん", "ちゃん", "マン", "侍", "民", "ファン", "@視聴者", "（初見）", "_0412", "_77", "123", "2号", "bot",
		"の部屋", "先輩", "好き", "太郎"};

	/** 投稿者名風のランダム名。 */
	public static String randomName(long seed, int salt) {
		int a = (int) (VideoScoring.rand(seed, 100 + salt * 2) * NAME_HEAD.length);
		int b = (int) (VideoScoring.rand(seed, 101 + salt * 2) * NAME_TAIL.length);
		return NAME_HEAD[Math.min(a, NAME_HEAD.length - 1)] + NAME_TAIL[Math.min(b, NAME_TAIL.length - 1)];
	}

	public static int desiredCount(long finalViews) {
		int n = (int) Math.round(3 + Math.sqrt(Math.max(0, finalViews)) * 1.2);
		return Math.max(3, Math.min(MAX_COMMENTS, n));
	}

	public static List<Comment> generate(Input in) {
		long seed = in.seed();
		int[] salt = {0};
		int total = desiredCount(in.finalViews());
		List<Comment> out = new ArrayList<>();
		int dur = Math.max(20, in.durationTicks());

		// --- 1. 撮れ高タグにひもづく時刻付きコメント（0〜3 秒後に www 系を集中） ---
		List<VideoScoring.Tag> onCam = new ArrayList<>();
		for (VideoScoring.Tag t : in.tags()) if (t.onCamera()) onCam.add(t);
		int tagBudget = (int) (total * 0.65);
		int perTagMax = Math.max(1, onCam.isEmpty() ? 1 : tagBudget / onCam.size());
		for (VideoScoring.Tag t : onCam) {
			if (out.size() >= tagBudget) break;
			int k = Math.min(perTagMax, Math.min(6, 1 + (int) Math.round(t.intensity() * 1.2 + VideoScoring.rand(seed, next(salt)) * 2)));
			List<String> pool = CommentPools.forType(t.type());
			for (int i = 0; i < k && out.size() < tagBudget; i++) {
				boolean laugh = i % 2 == 0;
				List<String> src = laugh ? CommentPools.LAUGH : pool;
				String text = pick(src, seed, next(salt));
				int tick = Math.min(dur - 1, t.tick() + (int) (VideoScoring.rand(seed, next(salt)) * 60)); // 0〜3 秒後
				out.add(make(seed, salt, text, tick, laugh ? WHITE : (t.type().flame >= 3 ? RED : WHITE)));
			}
		}
		// 映っていない出来事は「音だけ」の反応
		for (VideoScoring.Tag t : in.tags()) {
			if (t.onCamera() || out.size() >= total) continue;
			if (VideoScoring.rand(seed, next(salt)) < 0.5) {
				String text = pick(List.of("今なんか音しなかった？", "画面外で何か起きてない？", "音だけ聞こえて草", "映ってないけど絶対やばいやつ",
					"カメラ向けて！", "気になるw"), seed, next(salt));
				int tick = Math.min(dur - 1, t.tick() + (int) (VideoScoring.rand(seed, next(salt)) * 60));
				out.add(make(seed, salt, text, tick, CYAN));
			}
		}

		// --- 2. バズ ---
		if (in.buzz()) {
			int n = Math.min(Math.max(3, total / 8), 8);
			for (int i = 0; i < n; i++) out.add(scatter(seed, salt, dur, pick(CommentPools.BUZZ, seed, next(salt)), YELLOW));
		}
		// --- 3. 炎上 ---
		if (in.flame() >= 15) {
			int n = Math.min(1 + (int) (in.flame() / 12), Math.max(2, total / 5));
			for (int i = 0; i < n; i++) out.add(scatter(seed, salt, dur, pick(CommentPools.FLAME, seed, next(salt)), RED));
		}
		// --- 4. トーク ---
		if (in.talkRatio() >= 0.25) {
			int n = 1 + (int) (in.talkRatio() * 4);
			List<String> pool = CommentPools.forType(PrankType.SELFIE_TALK);
			for (int i = 0; i < n; i++) out.add(scatter(seed, salt, dur, pick(pool, seed, next(salt)), WHITE));
		}
		// --- 5. 使い回し ---
		if (in.repeated()) {
			int n = 1 + total / 12;
			for (int i = 0; i < n; i++) out.add(scatter(seed, salt, dur, pick(CommentPools.AGAIN, seed, next(salt)), PINK));
		}
		// --- 6. 何も映っていない・撮れ高が低い ---
		if (in.score() < 40) {
			int n = Math.max(2, total / 2);
			for (int i = 0; i < n && out.size() < total + 4; i++) out.add(scatter(seed, salt, dur, pick(CommentPools.EMPTY, seed, next(salt)), WHITE));
		}
		// --- 7. 汎用（残りを埋める。評価が高いほど好意的） ---
		List<String> fans = in.subscribers() >= 100 ? CommentPools.FANS : List.of();
		int guard = 0;
		while (out.size() < total && guard++ < 400) {
			double r = VideoScoring.rand(seed, next(salt));
			String text;
			int color = WHITE;
			if (!fans.isEmpty() && r < 0.12) { text = pick(fans, seed, next(salt)); color = CYAN; }
			else if (VideoScoring.rand(seed, next(salt)) < in.goodRate()) text = pick(CommentPools.POSITIVE, seed, next(salt));
			else text = pick(CommentPools.NEGATIVE, seed, next(salt));
			out.add(scatter(seed, salt, dur, text, color));
		}
		return out.size() > total + 12 ? new ArrayList<>(out.subList(0, total + 12)) : out;
	}

	private static Comment scatter(long seed, int[] salt, int dur, String text, int color) {
		int tick = (int) (VideoScoring.rand(seed, next(salt)) * (dur - 1));
		return make(seed, salt, text, tick, color);
	}

	private static Comment make(long seed, int[] salt, String text, int tick, int color) {
		// 書き込まれる時刻は再生数の伸びと同じ形（早いほど多い）。最初の数秒は誰も書いていない
		int appear = Math.max(40, ViewGrowth.inverse(VideoScoring.rand(seed, next(salt))));
		return new Comment(randomName(seed, next(salt)), text, tick, appear, color);
	}

	private static int next(int[] salt) { return 200 + salt[0]++; }

	private static String pick(List<String> pool, long seed, int salt) {
		int i = (int) (VideoScoring.rand(seed, salt) * pool.size());
		return pool.get(Math.min(i, pool.size() - 1));
	}

	private CommentGenerator() {}
}
