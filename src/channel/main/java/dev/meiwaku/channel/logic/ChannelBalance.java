package dev.meiwaku.channel.logic;

/**
 * 再生数・登録者・お金・炎上のバランス係数を 1 か所に集めたもの（MC非依存）。
 * 遊び心地を変えたいときはここだけ触る。tools/channel/run_tests.sh のシミュレーションが
 * 「普通に遊んで何本で銀・金の再生ボタンに届くか」を test.log に出す。
 */
public final class ChannelBalance {
	// --- 再生数 ---
	/** 撮れ高 → 再生数の係数。 */
	public static final double VIEW_COEF = 3.0;
	/** 撮れ高→再生数は少し上向きのカーブ（撮れ高が半分なら再生数は約 0.4 倍）。基準の撮れ高は「30 秒に撮れ高を詰め込んだ動画」くらい。 */
	public static final double VIEW_SCORE_EXP = 1.3, VIEW_SCORE_REF = 900.0;
	/** 登録者による伸び (1 + subs/これ)^0.5。 */
	public static final double VIEW_SUBS_SCALE = 800;
	/** バズる確率と倍率（5〜20 倍）。 */
	public static final double BUZZ_CHANCE = 0.04;
	public static final double BUZZ_MIN = 5.0, BUZZ_RANGE = 15.0;

	// --- 登録者（1 再生あたりの増加率 = BASE + SAT × 満足度、さらに高評価率を掛ける） ---
	public static final double SUB_RATE_BASE = 0.010;
	public static final double SUB_RATE_SAT = 0.26;
	/** 満足度 = 1 - exp(-撮れ高 / これ)。 */
	public static final double SATISFACTION_SCALE = 600.0;

	/** 過去に使ったネタ 1 回ごとの「またこれか」減点（上限つき）。 */
	public static final double AGAIN_PER_USE = 0.04, AGAIN_MAX = 0.4;

	// --- お金（再生数とは別係数。1 本目で最安の道具が 2〜3 個、5 本目くらいでドローン） ---
	public static final double YEN_PER_VIEW = 0.042;

	// --- 炎上 ---
	public static final double FLAME_SCALE = 0.75;
	public static final double FLAME_CAP_PER_VIDEO = 70.0;
	public static final double BAN_FLAME = 100.0;
	/** 良いことの動画 1 本で下がる炎上度の上限。 */
	public static final double RECOVER_CAP_PER_VIDEO = 35.0;
	/** 良いこと（flame がマイナス）の効き。回復動画 1 本で炎上度が 20〜30 ポイント下がる。 */
	public static final double RECOVER_SCALE = 0.7;
	/** アップロードのたびに炎上度が収まる割合（今の炎上度 × これ）。ゆるく収まるので、色々めちゃくちゃな動画は 5 本前後で 50%・10 本前後で 80%・回復なしで 17〜20 本目に BAN、悪質だけの動画は 5 本目前後で BAN。 */
	public static final double FLAME_SETTLE_PER_UPLOAD = 0.10;
	/** 炎上度がこれ以上（%）のとき再生数にボーナス（炎上商法）。 */
	public static final double HOT_FLAME = 50.0, HOT_VIEW_BONUS = 0.20;

	/** アップ前の炎上度 + 今回の増減 → アップ後の炎上度（0 未満にはならない）。 */
	public static double flameAfterUpload(double before, double gain) {
		return Math.max(0.0, before * (1.0 - FLAME_SETTLE_PER_UPLOAD) + gain);
	}
	/** 警告の段階（炎上度 %）。アップ後に初めて越えたとき警告。 */
	public static final double[] WARN_FLAME = {50.0, 80.0, 95.0};

	/** アップ前後の炎上度から、新しく越えた最も高い警告段階（0 = なし、1〜3）。 */
	public static int warnLevelCrossed(double before, double after) {
		int lv = 0;
		for (int i = 0; i < WARN_FLAME.length; i++) if (before < WARN_FLAME[i] && after >= WARN_FLAME[i]) lv = i + 1;
		return lv;
	}
	/** 1 秒あたりの炎上度の自然減。 */
	public static final double FLAME_DECAY_PER_SECOND = 1.0 / 900.0;
	/** チャンネル停止の長さ（実時間 3 分 = 3600 tick）。 */
	public static final long BAN_TICKS = 3600L;
	/** 停止中に下がらない炎上度（停止時にここへ）／停止が解けたときの上限。 */
	public static final double BAN_FLAME_HOLD = 70.0, UNBAN_FLAME_CAP = 30.0;

	// --- 再生ボタン ---
	public static final long SILVER_SUBS = 100_000L;
	public static final long GOLD_SUBS = 1_000_000L;

	/** お金は再生数ほど雪だるまにしない: 登録者が増えるほど 1 再生あたりを (1+subs/S)^-これ で割り引く。 */
	public static final double MONEY_SUBS_EXP = 0.3;

	/** 1 本の動画のお金（円）。 */
	public static long moneyFor(long views, long subs) {
		return (long) Math.floor(views * YEN_PER_VIEW * Math.pow(1.0 + Math.max(0, subs) / VIEW_SUBS_SCALE, -MONEY_SUBS_EXP));
	}

	/** SDカード 1 枚 = 30 秒（600 tick）。動画 1 本はクリップ 1〜数本。 */
	public static final int CLIP_TICKS = 600;
	/** 長い動画の撮れ高補正: (長さ/30秒)^-これ を撮れ高に掛ける（長いほど合計は増えるが、2 倍の長さで 2 倍にはならない）。 */
	public static final double LENGTH_EXP = 0.30;

	public static double lengthFactor(int durationTicks) {
		double n = Math.max(1.0, durationTicks / (double) CLIP_TICKS);
		return Math.pow(n, -LENGTH_EXP);
	}

	/** 撮れ高 → 再生数（登録者・揺らぎ・バズを掛ける前）。 */
	public static double viewsFromScore(double score) {
		if (score <= 0) return 0.0;
		return VIEW_COEF * VIEW_SCORE_REF * Math.pow(score / VIEW_SCORE_REF, VIEW_SCORE_EXP);
	}

	private ChannelBalance() {}
}
