package dev.meiwaku.channel.logic;

import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.core.replay.Recording;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * 動画の採点（MC非依存）。撮れ高 → 最終再生数・高評価・登録者増・お金・炎上度。
 * <pre>
 * 撮れ高 = Σ(type.score × intensity × (映ってる?1:0.25) × 逓減(1,0.7,0.5,0.35,…) × 「またこれか」)
 *        × (1 + 種類ボーナス) + コンボ + 自撮りトーク … × 間延び係数
 * 最終再生数 = 床(2〜41) + 撮れ高 × 1.6 × (1+登録者/1000)^0.5 × 揺らぎ × 熱量 × バズ(低確率で ×5〜×20)
 * </pre>
 */
public final class VideoScoring {
	public static final double VIEW_COEF = ChannelBalance.VIEW_COEF;
	public static final double YEN_PER_VIEW = ChannelBalance.YEN_PER_VIEW;
	/** 何も映らない区間がこれ（tick）を超えると間延び（10 秒）。 */
	public static final int BORING_GAP_TICKS = 200;
	/** 別種のネタが続けて起きたらコンボとみなす間隔（10 秒）。 */
	public static final int COMBO_WINDOW_TICKS = 200;
	public static final double FLAME_SCALE = ChannelBalance.FLAME_SCALE;
	public static final double FLAME_CAP_PER_VIDEO = ChannelBalance.FLAME_CAP_PER_VIDEO;
	/** 炎上度がこれ以上でチャンネル停止。 */
	public static final double BAN_FLAME = ChannelBalance.BAN_FLAME;
	public static final double DEFAULT_BUZZ_CHANCE = ChannelBalance.BUZZ_CHANCE;
	private static final double[] DECAY = {1.0, 0.7, 0.5, 0.35};

	/** 全クリップをつないだ通し時間軸での撮れ高タグ。 */
	public record Tag(int tick, PrankType type, float intensity, boolean onCamera, String detail) {}

	/**
	 * @param clips      動画にするクリップ（順番どおり）
	 * @param subscribers アップ時点の登録者数
	 * @param pastUses   過去の動画で使ったネタの回数（PrankType.name() → 回数）
	 * @param seed       動画IDから作る種（同じ種なら同じ結果）
	 * @param buzzChance バズる確率（通常 {@link #DEFAULT_BUZZ_CHANCE}。テストでは 0 にもできる）
	 */
	public record Input(List<Recording.Header> clips, long subscribers, Map<String, Integer> pastUses, long seed, double buzzChance, double channelFlame) {
		public Input(List<Recording.Header> clips, long subscribers, Map<String, Integer> pastUses, long seed, double buzzChance) {
			this(clips, subscribers, pastUses, seed, buzzChance, 0.0);
		}
		public Input(List<Recording.Header> clips, long subscribers, Map<String, Integer> pastUses, long seed) {
			this(clips, subscribers, pastUses, seed, DEFAULT_BUZZ_CHANCE, 0.0);
		}
	}

	public record Result(
		double score, double baseSum, double varietyBonus, double comboBonus, double talkBonus,
		double boringFactor, int distinctTypes, int combos, int onCameraTags, int durationTicks,
		long views, boolean buzz, double buzzMultiplier, long likes, double goodRate,
		long subscribersGained, long money, double flameGain, Map<String, Integer> typeCounts) {}

	/** 複数クリップを時間軸でつないでタグを集める（tick 昇順）。 */
	public static List<Tag> mergeTags(List<Recording.Header> clips) {
		List<Tag> tags = new ArrayList<>();
		int offset = 0;
		for (Recording.Header h : clips) {
			for (Recording.PrankTag t : h.tags()) {
				PrankType ty = PrankType.byName(t.type());
				if (ty == null) continue;
				tags.add(new Tag(offset + Math.max(0, t.tick()), ty, clampIntensity(t.intensity()), t.onCamera(),
					t.detail() == null ? "" : t.detail()));
			}
			offset += Math.max(0, h.durationTicks());
		}
		tags.sort(Comparator.comparingInt(Tag::tick));
		return tags;
	}

	public static int totalDuration(List<Recording.Header> clips) {
		long d = 0;
		for (Recording.Header h : clips) d += Math.max(0, h.durationTicks());
		return (int) Math.min(Integer.MAX_VALUE, d);
	}

	private static float clampIntensity(float v) {
		if (Float.isNaN(v)) return 1.0F;
		return Math.max(0.2F, Math.min(4.0F, v));
	}

	/** n 回目（0 始まり）の同種ネタの価値。 */
	public static double decay(int n) {
		if (n < DECAY.length) return DECAY[n];
		return DECAY[DECAY.length - 1] * Math.pow(0.8, n - DECAY.length + 1);
	}

	public static Result score(Input in) {
		List<Tag> tags = mergeTags(in.clips());
		int duration = totalDuration(in.clips());
		long selfie = 0, talk = 0;
		for (Recording.Header h : in.clips()) { selfie += Math.max(0, h.selfieTicks()); talk += Math.max(0, h.talkTicks()); }

		// --- 1. ネタごとの点（逓減・またこれか） ---
		Map<PrankType, Integer> seen = new EnumMap<>(PrankType.class);
		Map<String, Integer> counts = new java.util.TreeMap<>();
		double[] contrib = new double[tags.size()];
		double base = 0;
		for (int i = 0; i < tags.size(); i++) {
			Tag t = tags.get(i);
			int n = seen.merge(t.type(), 1, Integer::sum) - 1;
			counts.merge(t.type().name(), 1, Integer::sum);
			int past = in.pastUses() == null ? 0 : in.pastUses().getOrDefault(t.type().name(), 0);
			double again = 1.0 - Math.min(ChannelBalance.AGAIN_MAX, ChannelBalance.AGAIN_PER_USE * past);
			double v = t.type().score * t.intensity() * (t.onCamera() ? 1.0 : 0.25) * decay(n) * again;
			contrib[i] = v;
			base += v;
		}

		// --- 2. 種類ボーナス（映っている種類の数） ---
		EnumSet<PrankType> onCamTypes = EnumSet.noneOf(PrankType.class);
		int onCam = 0;
		for (Tag t : tags) if (t.onCamera()) { onCamTypes.add(t.type()); onCam++; }
		int k = onCamTypes.size();
		double varietyRate = k <= 1 ? 0.0 : Math.min(0.8, 0.12 * (k - 1));
		double variety = base * varietyRate;

		// --- 3. コンボ（10 秒以内に別種） ---
		double combo = 0;
		int combos = 0;
		Tag prev = null;
		for (int i = 0; i < tags.size(); i++) {
			Tag t = tags.get(i);
			if (!t.onCamera()) continue;
			if (prev != null && prev.type() != t.type() && t.tick() - prev.tick() <= COMBO_WINDOW_TICKS) {
				combos++;
				combo += contrib[i] * 0.3;
			}
			prev = t;
		}

		// --- 4. 自撮りトーク（talk / 全体） ---
		double talkRatio = duration > 0 ? Math.min(1.0, talk / (double) duration) : 0.0;
		double talkMul = 0.35 * Math.min(1.0, talkRatio * 2.5);
		double talkAdd = 30.0 * talkRatio;

		// --- 5. 間延び（映っているネタが 30 秒以上ない区間） ---
		double boringFactor = boring(tags, duration);

		// 長い動画（SDカードを複数枚つなぐ）は少しだけ有利。2 倍の長さでも 2 倍にはならない
		double lengthFactor = ChannelBalance.lengthFactor(duration);
		double core = (base + variety + combo) * (1.0 + talkMul) * boringFactor * lengthFactor;
		double talkBonus = (base + variety + combo) * talkMul * boringFactor * lengthFactor + talkAdd;
		double score = Math.max(0.0, core + talkAdd);

		// --- 6. 炎上度 ---
		double flame = 0;
		for (Tag t : tags) {
			double raw = t.type().flame * t.intensity();
			// 悪さは映っていなくても少し炎上する。良いことは映っている（onCamera）ものだけが好感度を戻す
			if (raw > 0) flame += raw * FLAME_SCALE * (t.onCamera() ? 1.0 : 0.3);
			else if (t.onCamera()) flame += raw * ChannelBalance.RECOVER_SCALE;
		}
		flame = Math.max(-ChannelBalance.RECOVER_CAP_PER_VIDEO, Math.min(FLAME_CAP_PER_VIDEO, flame));

		// --- 7. 再生数 ---
		long seed = in.seed();
		double mult = Math.sqrt(1.0 + Math.max(0, in.subscribers()) / ChannelBalance.VIEW_SUBS_SCALE);
		// 炎上商法: 動画自体が燃えている（今回の炎上度）か、チャンネルの炎上度が高いと再生が少し増える
		double heat = 1.0 + Math.min(0.1, Math.max(0, flame) * 0.004)
			+ (in.channelFlame() >= ChannelBalance.HOT_FLAME ? ChannelBalance.HOT_VIEW_BONUS : 0.0);
		double noise = 0.8 + 0.5 * rand(seed, 1);
		boolean buzz = score > 20.0 && rand(seed, 2) < in.buzzChance();
		double buzzMult = buzz ? ChannelBalance.BUZZ_MIN + ChannelBalance.BUZZ_RANGE * Math.pow(rand(seed, 3), 2.0) : 1.0;
		double floorViews = 2.0 + Math.floor(Math.pow(rand(seed, 4), 2.0) * 40.0);
		long views = (long) (floorViews + ChannelBalance.viewsFromScore(score) * mult * noise * heat * buzzMult);

		// --- 8. 評価・登録者・お金 ---
		double sat = 1.0 - Math.exp(-score / ChannelBalance.SATISFACTION_SCALE);
		double goodRate = clamp(0.55 + 0.40 * sat - Math.min(0.35, Math.max(0, flame) * 0.01), 0.20, 0.98);
		long likes = likesFor(views, goodRate);
		double subRate = ChannelBalance.SUB_RATE_BASE + ChannelBalance.SUB_RATE_SAT * sat;
		long subs = (long) Math.floor(views * subRate * goodRate + rand(seed, 5));
		long money = ChannelBalance.moneyFor(views, in.subscribers());

		return new Result(score, base, variety, combo, talkBonus, boringFactor, k, combos, onCam, duration,
			views, buzz, buzzMult, likes, goodRate, Math.max(0, subs), money, flame, counts);
	}

	/** 高評価数（表示用に最終再生数と高評価率から再計算できるようにしておく）。 */
	public static long likesFor(long views, double goodRate) {
		return Math.max(0, Math.round(views * 0.06 * goodRate));
	}

	/** 間延び係数 0.4〜1.0（1.0 = 間延びなし）。 */
	public static double boring(List<Tag> tags, int duration) {
		if (duration <= 0) return 1.0;
		List<Integer> ev = new ArrayList<>();
		ev.add(0);
		for (Tag t : tags) if (t.onCamera()) ev.add(Math.min(duration, t.tick()));
		ev.add(duration);
		ev.sort(Integer::compare);
		long boringTicks = 0;
		for (int i = 1; i < ev.size(); i++) {
			int gap = ev.get(i) - ev.get(i - 1);
			if (gap > BORING_GAP_TICKS) boringTicks += gap - BORING_GAP_TICKS;
		}
		return Math.max(0.4, 1.0 - 0.9 * boringTicks / (double) duration);
	}

	/** 動画 ID などの種から 0..1 の決定的乱数（salt ごとに別の値）。 */
	public static double rand(long seed, int salt) {
		long z = seed + (salt + 1) * 0x9E3779B97F4A7C15L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		z ^= (z >>> 31);
		return (z >>> 11) * (1.0 / (1L << 53));
	}

	private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

	/** 炎上度の自然減（1 秒あたり）。 */
	public static final double FLAME_DECAY_PER_SECOND = ChannelBalance.FLAME_DECAY_PER_SECOND;

	private VideoScoring() {}
}
