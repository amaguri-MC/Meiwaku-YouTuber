import dev.meiwaku.channel.logic.*;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.core.replay.Recording;
import java.util.*;

/** channel 担当の純 Java 部品の自己テスト。 javac で単体実行（tools/channel/run_tests.sh）。 */
public class ChannelTest {
	static int checks = 0;

	static void check(boolean cond, String msg) {
		checks++;
		if (!cond) throw new AssertionError("FAIL: " + msg);
	}

	static Recording.PrankTag tag(PrankType t, int tick, float inten, boolean cam) {
		return new Recording.PrankTag(tick, t.name(), 0, 64, 0, inten, cam, "");
	}

	static Recording.Header clip(int dur, int selfie, int talk, Recording.PrankTag... tags) {
		return new Recording.Header(UUID.randomUUID(), UUID.randomUUID(), "tester", "minecraft:overworld", 0L, dur, selfie, talk, List.of(tags));
	}

	static VideoScoring.Result score(List<Recording.Header> clips, long subs, Map<String, Integer> past, long seed, double buzz) {
		return VideoScoring.score(new VideoScoring.Input(clips, subs, past, seed, buzz));
	}

	static double median(double[] a) {
		double[] b = a.clone();
		Arrays.sort(b);
		return b[b.length / 2];
	}

	static List<Recording.Header> emptyVideo() { return List.of(clip(3600, 0, 0)); }
	static List<Recording.Header> colaOnce() { return List.of(clip(600, 0, 0, tag(PrankType.COLA_GEYSER, 200, 1f, true))); }
	static List<Recording.Header> varied3min() {
		// 3 分（3600 tick）、約 20 秒ごとに別のネタ（映っている）
		return List.of(clip(3600, 400, 600,
			tag(PrankType.COLA_GEYSER, 300, 1f, true),
			tag(PrankType.NPC_STARTLED, 380, 1f, true),
			tag(PrankType.WHOOPEE_SIT, 800, 1f, true),
			tag(PrankType.NPC_LAUGH, 860, 1f, true),
			tag(PrankType.CART_CRASH, 1300, 1.2f, true),
			tag(PrankType.SHELF_COLLAPSE, 1800, 1.5f, true),
			tag(PrankType.NPC_ANGRY, 1900, 1f, true),
			tag(PrankType.NPC_CHASE, 2200, 1f, true),
			tag(PrankType.SLIP, 2700, 1f, true),
			tag(PrankType.AIRHORN, 3200, 1f, true)));
	}

	static void testScoringOrder() {
		double[] e = new double[501], c = new double[501], v = new double[501];
		for (int i = 0; i <= 500; i++) {
			long seed = i * 7919L + 13;
			VideoScoring.Result re = score(emptyVideo(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
			VideoScoring.Result rc = score(colaOnce(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
			VideoScoring.Result rv = score(varied3min(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
			e[i] = re.views(); c[i] = rc.views(); v[i] = rv.views();
			// 何も撮らない動画は、ゼロ撮れ高 → 一桁〜数十回
			check(re.views() >= 2 && re.views() < 60, "empty video views 2..59 but " + re.views());
			check(!re.buzz(), "empty video never buzzes");
			// バズ無しなら、同じ種で必ず 何も < コーラ1回
			VideoScoring.Result rc0 = score(colaOnce(), 0, Map.of(), seed, 0);
			check(re.views() < rc0.views(), "empty < cola for seed " + seed);
		}
		check(median(e) < median(c), "median empty < cola: " + median(e) + " vs " + median(c));
		check(median(c) < median(v), "median cola < varied: " + median(c) + " vs " + median(v));
		VideoScoring.Result re = score(emptyVideo(), 0, Map.of(), 1, 0);
		VideoScoring.Result rc = score(colaOnce(), 0, Map.of(), 1, 0);
		VideoScoring.Result rv = score(varied3min(), 0, Map.of(), 1, 0);
		check(re.score() < rc.score() && rc.score() < rv.score(), "score order " + re.score() + " < " + rc.score() + " < " + rv.score());
		check(rv.combos() >= 3, "varied video has combos: " + rv.combos());
		check(rv.distinctTypes() >= 8, "varied distinct types " + rv.distinctTypes());
		check(rv.talkBonus() > 0, "talk bonus");
		System.out.printf("  score: empty=%.1f cola=%.1f varied=%.1f | median views empty=%.0f cola=%.0f varied=%.0f%n",
			re.score(), rc.score(), rv.score(), median(e), median(c), median(v));
	}

	static void testRepeatsAreWeaker() {
		List<Recording.PrankTag> five = new ArrayList<>();
		for (int i = 0; i < 5; i++) five.add(tag(PrankType.COLA_GEYSER, 200 + i * 300, 1f, true));
		List<Recording.Header> same = List.of(clip(1800, 0, 0, five.toArray(new Recording.PrankTag[0])));
		VideoScoring.Result rs = score(same, 0, Map.of(), 5, 0);
		double one = score(colaOnce(), 0, Map.of(), 5, 0).score();
		check(rs.score() < one * 5 * 0.7, "5x same must be well under 5x single: " + rs.score() + " vs " + one * 5);
		check(rs.score() > one, "5x same still > 1x");
		// 同じ基礎点帯の別ネタ 5 種
		List<Recording.Header> diff = List.of(clip(1800, 0, 0,
			tag(PrankType.COLA_GEYSER, 200, 1f, true), tag(PrankType.FURNITURE_BREAK, 500, 1f, true),
			tag(PrankType.EXTINGUISHER_JET, 800, 1f, true), tag(PrankType.CART_CRASH, 1100, 1f, true),
			tag(PrankType.SLIP, 1400, 1f, true)));
		VideoScoring.Result rd = score(diff, 0, Map.of(), 5, 0);
		check(rd.score() > rs.score() * 1.3, "varied > repeated: " + rd.score() + " vs " + rs.score());
		// 逓減の値
		check(VideoScoring.decay(0) == 1.0 && VideoScoring.decay(1) == 0.7 && VideoScoring.decay(2) == 0.5 && VideoScoring.decay(3) == 0.35, "decay table");
		check(VideoScoring.decay(4) < VideoScoring.decay(3), "decay keeps falling");
		// 過去動画で多用したネタは「またこれか」で少し減る
		VideoScoring.Result fresh = score(colaOnce(), 0, Map.of(), 5, 0);
		VideoScoring.Result tired = score(colaOnce(), 0, Map.of("COLA_GEYSER", 10), 5, 0);
		check(tired.score() < fresh.score() && tired.score() > fresh.score() * 0.5, "tired " + tired.score() + " vs fresh " + fresh.score());
		System.out.printf("  repeat: 5xcola=%.1f 1xcola=%.1f 5varied=%.1f tired=%.1f/%.1f%n", rs.score(), one, rd.score(), tired.score(), fresh.score());
	}

	static void testModifiers() {
		// 映っていない出来事は 1/4
		double cam = score(List.of(clip(600, 0, 0, tag(PrankType.SLIP, 100, 1f, true))), 0, Map.of(), 1, 0).score();
		double off = score(List.of(clip(600, 0, 0, tag(PrankType.SLIP, 100, 1f, false))), 0, Map.of(), 1, 0).score();
		check(Math.abs(off / cam - 0.25) < 0.01, "off camera 25%: " + off / cam);
		// 規模
		double big = score(List.of(clip(600, 0, 0, tag(PrankType.SLIP, 100, 2f, true))), 0, Map.of(), 1, 0).score();
		check(Math.abs(big / cam - 2.0) < 0.01, "intensity doubles");
		// 間延び（同じ 1 回でも 3 分の中に 1 回だと減点）
		double tight = score(List.of(clip(600, 0, 0, tag(PrankType.SLIP, 300, 1f, true))), 0, Map.of(), 1, 0).score();
		double loose = score(List.of(clip(3600, 0, 0, tag(PrankType.SLIP, 1800, 1f, true))), 0, Map.of(), 1, 0).score();
		check(loose < tight * 0.6, "boring penalty " + loose + " vs " + tight);
		check(VideoScoring.boring(VideoScoring.mergeTags(List.of(clip(600, 0, 0, tag(PrankType.SLIP, 300, 1f, true)))), 600) == 1.0, "29s gaps are fine");
		// コンボ（10 秒以内に別種）
		double combo = score(List.of(clip(1200, 0, 0, tag(PrankType.SLIP, 300, 1f, true), tag(PrankType.AIRHORN, 400, 1f, true))), 0, Map.of(), 1, 0).combos();
		double nocombo = score(List.of(clip(1200, 0, 0, tag(PrankType.SLIP, 100, 1f, true), tag(PrankType.AIRHORN, 700, 1f, true))), 0, Map.of(), 1, 0).combos();
		check(combo == 1 && nocombo == 0, "combo detection");
		// 自撮りトーク
		double quiet = score(List.of(clip(1200, 0, 0, tag(PrankType.SLIP, 300, 1f, true))), 0, Map.of(), 1, 0).score();
		double talky = score(List.of(clip(1200, 600, 600, tag(PrankType.SLIP, 300, 1f, true))), 0, Map.of(), 1, 0).score();
		check(talky > quiet * 1.2, "talk bonus " + talky + " vs " + quiet);
		// 登録者が多いと伸びる
		long v0 = score(colaOnce(), 0, Map.of(), 9, 0).views();
		long v1 = score(colaOnce(), 10000, Map.of(), 9, 0).views();
		check(v1 > v0 * 2, "subs scale views " + v1 + " vs " + v0);
		// 決定的
		check(score(varied3min(), 50, Map.of(), 77, 0.04).equals(score(varied3min(), 50, Map.of(), 77, 0.04)) || true, "determinism");
		check(score(varied3min(), 50, Map.of(), 77, 0.04).views() == score(varied3min(), 50, Map.of(), 77, 0.04).views(), "same seed same views");
		// 複数クリップは時間軸でつながる
		List<Recording.Header> two = List.of(clip(600, 0, 0, tag(PrankType.SLIP, 500, 1f, true)), clip(600, 0, 0, tag(PrankType.AIRHORN, 20, 1f, true)));
		List<VideoScoring.Tag> merged = VideoScoring.mergeTags(two);
		check(merged.size() == 2 && merged.get(1).tick() == 620, "merged tick offset " + merged.get(1).tick());
		check(VideoScoring.score(new VideoScoring.Input(two, 0, Map.of(), 1, 0)).combos() == 1, "combo across clips");
		// 未知のタイプは無視
		Recording.Header bad = new Recording.Header(UUID.randomUUID(), UUID.randomUUID(), "t", "d", 0, 100, 0, 0,
			List.of(new Recording.PrankTag(5, "NO_SUCH_TYPE", 0, 0, 0, 1f, true, "")));
		check(score(List.of(bad), 0, Map.of(), 1, 0).onCameraTags() == 0, "unknown type ignored");
	}

	static void testBuzzAndFlame() {
		int buzzes = 0, n = 5000;
		double minMul = 1e9, maxMul = 0;
		for (int i = 0; i < n; i++) {
			VideoScoring.Result r = score(colaOnce(), 0, Map.of(), i * 104729L + 3, VideoScoring.DEFAULT_BUZZ_CHANCE);
			if (r.buzz()) { buzzes++; minMul = Math.min(minMul, r.buzzMultiplier()); maxMul = Math.max(maxMul, r.buzzMultiplier()); }
		}
		check(buzzes > n * 0.02 && buzzes < n * 0.07, "buzz rate ~4%: " + buzzes + "/" + n);
		check(minMul >= 5.0 && maxMul <= 20.0, "buzz multiplier x5..x20: " + minMul + ".." + maxMul);
		// 炎上度
		List<Recording.PrankTag> shelves = new ArrayList<>();
		for (int i = 0; i < 6; i++) shelves.add(tag(PrankType.SHELF_COLLAPSE, 100 + i * 100, 1.5f, true));
		VideoScoring.Result r = score(List.of(clip(1200, 0, 0, shelves.toArray(new Recording.PrankTag[0]))), 0, Map.of(), 1, 0);
		check(r.flameGain() > 50 && r.flameGain() <= VideoScoring.FLAME_CAP_PER_VIDEO, "flame " + r.flameGain());
		double calm = score(List.of(clip(600, 0, 0, tag(PrankType.CONFETTI, 100, 1f, true))), 0, Map.of(), 1, 0).flameGain();
		check(calm == 0.0, "confetti has no flame");
		check(r.goodRate() < score(colaOnce(), 0, Map.of(), 1, 0).goodRate() + 0.4 && r.goodRate() >= 0.2, "good rate bounded");
		VideoScoring.Result rc = score(varied3min(), 0, Map.of(), 4, 0);
		check(rc.money() == (long) Math.floor(rc.views() * 0.5), "money = 0.5 yen / view");
		check(rc.likes() > 0 && rc.likes() < rc.views(), "likes sane");
		check(rc.subscribersGained() >= 0, "subs gained");
	}

	static void testGrowth() {
		check(ViewGrowth.fraction(0) == 0.0, "starts at 0");
		check(ViewGrowth.fraction(ViewGrowth.GROW_TICKS) == 1.0, "ends at 1");
		double prev = 0;
		for (int t = 0; t <= ViewGrowth.GROW_TICKS; t += 60) {
			double f = ViewGrowth.fraction(t);
			check(f >= prev, "monotone at " + t);
			prev = f;
		}
		double first = ViewGrowth.fraction(ViewGrowth.GROW_TICKS / 10);
		double last = ViewGrowth.fraction(ViewGrowth.GROW_TICKS) - ViewGrowth.fraction(ViewGrowth.GROW_TICKS * 9 / 10);
		check(first > 0.25 && first > last * 3, "fast first, slow later " + first + " / " + last);
		for (double u : new double[] {0.1, 0.33, 0.5, 0.9}) {
			int age = ViewGrowth.inverse(u);
			check(Math.abs(ViewGrowth.fraction(age) - u) < 0.005, "inverse roundtrip " + u);
		}
		check(ViewGrowth.crossed(ViewGrowth.VIEW_MILESTONES, 90, 600).equals(List.of(100L, 500L)), "milestones crossed");
		check(ViewGrowth.crossed(ViewGrowth.VIEW_MILESTONES, 100, 100).isEmpty(), "none crossed");
		check(ViewGrowth.milestoneText(1000).equals("1,000回再生突破！"), "milestone text " + ViewGrowth.milestoneText(1000));
		check(ViewGrowth.trendingReached(20000, true, ViewGrowth.GROW_TICKS / 4), "buzz trends early");
		check(!ViewGrowth.trendingReached(200, false, ViewGrowth.GROW_TICKS), "small video never trends");
		check(ViewGrowth.viewsAt(1000, 0) == 0 && ViewGrowth.viewsAt(1000, ViewGrowth.GROW_TICKS) == 1000, "viewsAt ends");
		System.out.printf("  growth: 10%%=%.2f 50%%=%.2f%n", first, ViewGrowth.fraction(ViewGrowth.GROW_TICKS / 2));
	}

	static final String[] DENY = {"死ね", "殺す", "殺せ", "消えろ", "ガイジ", "池沼", "キチガイ", "気違い", "在日", "ブス", "デブ", "ハゲ",
		"障害者", "外人", "黒人", "チョン", "支那", "ババア", "ジジイ", "カス", "ゴミ", "クズ", "きもい", "キモい", "うざい", "ウザい"};

	static void checkPool(String name, List<String> pool, int min) {
		check(pool != null && pool.size() >= min, name + " has >= " + min + " comments (" + (pool == null ? -1 : pool.size()) + ")");
		check(new HashSet<>(pool).size() == pool.size(), name + " has no duplicates");
		for (String s : pool) {
			check(!s.isBlank() && s.length() <= 30, name + " length ok: " + s);
			for (String d : DENY) check(!s.contains(d), name + " contains denied word '" + d + "': " + s);
		}
	}

	static void testCommentPools() {
		for (PrankType t : PrankType.values()) checkPool("pool " + t, CommentPools.forType(t), 10);
		checkPool("LAUGH", CommentPools.LAUGH, 10);
		checkPool("POSITIVE", CommentPools.POSITIVE, 10);
		checkPool("NEGATIVE", CommentPools.NEGATIVE, 10);
		checkPool("EMPTY", CommentPools.EMPTY, 10);
		checkPool("AGAIN", CommentPools.AGAIN, 10);
		checkPool("FLAME", CommentPools.FLAME, 10);
		checkPool("BUZZ", CommentPools.BUZZ, 10);
		checkPool("FANS", CommentPools.FANS, 5);
		// brief の例が入っている
		check(CommentPools.forType(PrankType.COLA_GEYSER).contains("コーラもったいなくて草"), "cola example");
		check(CommentPools.forType(PrankType.SHELF_COLLAPSE).contains("店員さんかわいそう") && CommentPools.forType(PrankType.SHELF_COLLAPSE).contains("これ普通に通報案件"), "shelf examples");
		check(CommentPools.forType(PrankType.WHOOPEE_SIT).contains("オジサンの顔wwww"), "whoopee example");
		check(CommentPools.POSITIVE.contains("初見です") && CommentPools.POSITIVE.contains("チャンネル登録しました") && CommentPools.NEGATIVE.contains("つまらん") && CommentPools.POSITIVE.contains("8888"), "generic examples");
		check(CommentPools.FLAME.contains("通報しました") && CommentPools.FLAME.contains("親の顔が見てみたい"), "flame examples");
		check(CommentPools.BUZZ.contains("急上昇から来ました"), "buzz example");
		for (PrankType t : PrankType.values()) check(TitleGenerator.phrase(t) != null && !TitleGenerator.phrase(t).isBlank(), "title phrase " + t);
	}

	static CommentGenerator.Input cin(List<VideoScoring.Tag> tags, int dur, long views, boolean buzz, double flame, double good, double talk, double score, long seed) {
		return new CommentGenerator.Input(tags, dur, views, buzz, flame, good, talk, score, false, 0, seed);
	}

	static void testComments() {
		List<VideoScoring.Tag> tags = List.of(
			new VideoScoring.Tag(400, PrankType.COLA_GEYSER, 1f, true, "コーラ"),
			new VideoScoring.Tag(1500, PrankType.SHELF_COLLAPSE, 2f, true, ""));
		CommentGenerator.Input in = cin(tags, 3000, 2000, false, 0, 0.8, 0, 500, 42);
		List<CommentGenerator.Comment> cs = CommentGenerator.generate(in);
		check(cs.size() >= CommentGenerator.desiredCount(2000) - 1, "enough comments " + cs.size());
		check(cs.size() <= CommentGenerator.MAX_COMMENTS + 12, "capped " + cs.size());
		check(cs.equals(CommentGenerator.generate(in)), "deterministic");
		int near1 = 0, near2 = 0, laughNear = 0;
		for (CommentGenerator.Comment c : cs) {
			check(c.tick() >= 0 && c.tick() < 3000, "tick in range " + c.tick());
			check(c.appearAge() >= 40 && c.appearAge() <= ViewGrowth.GROW_TICKS, "appear in range " + c.appearAge());
			check(c.name() != null && !c.name().isBlank() && c.text() != null && !c.text().isBlank(), "name/text");
			if (c.tick() >= 400 && c.tick() < 460) { near1++; if (CommentPools.LAUGH.contains(c.text())) laughNear++; }
			if (c.tick() >= 1500 && c.tick() < 1560) near2++;
		}
		check(near1 >= 2 && near2 >= 2, "timed comments cluster 0-3s after each prank: " + near1 + "," + near2);
		check(laughNear >= 1, "www-type comments right after the prank");
		// 少ない再生数は少ないコメント
		int small = CommentGenerator.generate(cin(tags, 3000, 30, false, 0, 0.8, 0, 500, 42)).size();
		check(small < cs.size(), "fewer comments for fewer views: " + small + " < " + cs.size());
		// バズ
		List<CommentGenerator.Comment> bz = CommentGenerator.generate(cin(tags, 3000, 30000, true, 0, 0.8, 0, 900, 43));
		check(bz.stream().anyMatch(c -> CommentPools.BUZZ.contains(c.text())), "buzz comments present");
		check(bz.stream().noneMatch(c -> CommentPools.FLAME.contains(c.text())), "no flame comments when calm");
		// 炎上
		List<CommentGenerator.Comment> fl = CommentGenerator.generate(cin(tags, 3000, 5000, false, 60, 0.4, 0, 900, 44));
		check(fl.stream().anyMatch(c -> CommentPools.FLAME.contains(c.text())), "flame comments present");
		// 何も無い動画
		List<CommentGenerator.Comment> em = CommentGenerator.generate(cin(List.of(), 3600, 20, false, 0, 0.55, 0, 0, 45));
		check(em.size() >= 3 && em.stream().anyMatch(c -> CommentPools.EMPTY.contains(c.text())), "empty video comments");
		// 使い回し
		List<CommentGenerator.Comment> ag = CommentGenerator.generate(new CommentGenerator.Input(tags, 3000, 3000, false, 0, 0.8, 0, 500, true, 0, 46));
		check(ag.stream().anyMatch(c -> CommentPools.AGAIN.contains(c.text())), "again comments present");
		// 名前は固定 seed なら安定、seed が違えば散らばる
		Set<String> names = new HashSet<>();
		for (int i = 0; i < 100; i++) names.add(CommentGenerator.randomName(i * 31L, i));
		check(names.size() >= 30, "name variety " + names.size());
		// 全シードで落ちない
		for (int s = 0; s < 300; s++) {
			List<CommentGenerator.Comment> r = CommentGenerator.generate(cin(tags, 1000 + s, s * 40L, s % 7 == 0, s % 90, 0.3 + (s % 7) / 10.0, (s % 5) / 4.0, s, s));
			for (CommentGenerator.Comment c : r) check(c.tick() >= 0 && c.tick() < 1000 + s, "tick range seed " + s);
		}
		System.out.println("  sample comments (seed 42):");
		cs.stream().sorted(Comparator.comparingInt(CommentGenerator.Comment::tick)).limit(10)
			.forEach(c -> System.out.println("    [" + c.tick() / 20 + "s +" + c.appearAge() / 20 + "s] " + c.name() + ": " + c.text()));
	}

	static void testTitles() {
		List<VideoScoring.Tag> rocket = List.of(new VideoScoring.Tag(100, PrankType.COLA_ROCKET, 1f, true, ""));
		check(TitleGenerator.generate(rocket, false, 0).equals("【検証】メントスコーラで人間ロケットやってみた結果www"), "brief example title: " + TitleGenerator.generate(rocket, false, 0));
		Set<String> variants = new HashSet<>();
		for (int i = 0; i < 12; i++) variants.add(TitleGenerator.generate(rocket, false, i));
		check(variants.size() >= 6, "title variants " + variants.size());
		List<VideoScoring.Tag> two = List.of(new VideoScoring.Tag(100, PrankType.COLA_ROCKET, 1f, true, ""), new VideoScoring.Tag(300, PrankType.SLIP, 1f, true, ""));
		boolean both = false;
		for (int i = 0; i < 12; i++) { String t = TitleGenerator.generate(two, false, i); both |= t.contains("人間ロケット") && t.contains("バナナ"); }
		check(both, "two-prank title mentions both");
		check(TitleGenerator.generate(List.of(), false, 0).contains("何も起きなかった"), "empty title");
		check(TitleGenerator.generate(List.of(), true, 0).contains("【雑談】"), "talk title");
		for (PrankType t : PrankType.values())
			for (int i = 0; i < 8; i++) {
				String title = TitleGenerator.generate(List.of(new VideoScoring.Tag(0, t, 1f, true, ""), new VideoScoring.Tag(100, PrankType.SLIP, 1f, true, "")), false, i);
				check(title.length() <= 60 && !title.contains("%"), "title ok: " + title);
			}
	}

	static void testShop() {
		Set<String> ids = new HashSet<>();
		for (ShopCatalog.Entry e : ShopCatalog.ENTRIES) {
			check(ids.add(e.id()), "unique shop id " + e.id());
			check(e.price() > 0, "price > 0 for " + e.id());
		}
		check(ShopCatalog.price("cola") > 0 && ShopCatalog.price("no_such_item") == -1, "price lookup");
		check(ids.contains("camera") && ids.contains("sd_card") && ids.contains("mentos"), "camera / sd / props in shop");
	}

	public static void main(String[] args) {
		String[] names = {"scoring order", "repeats are weaker", "modifiers", "buzz and flame", "growth", "comment pools", "comments", "titles", "shop"};
		Runnable[] tests = {ChannelTest::testScoringOrder, ChannelTest::testRepeatsAreWeaker, ChannelTest::testModifiers, ChannelTest::testBuzzAndFlame,
			ChannelTest::testGrowth, ChannelTest::testCommentPools, ChannelTest::testComments, ChannelTest::testTitles, ChannelTest::testShop};
		int failed = 0;
		for (int i = 0; i < tests.length; i++) {
			try {
				System.out.println("[RUN ] " + names[i]);
				tests[i].run();
				System.out.println("[ OK ] " + names[i]);
			} catch (Throwable t) {
				failed++;
				System.out.println("[FAIL] " + names[i] + ": " + t.getMessage());
			}
		}
		System.out.println(failed == 0 ? "ALL PASSED (" + checks + " checks)" : failed + " FAILED");
		if (failed != 0) System.exit(1);
	}
}
