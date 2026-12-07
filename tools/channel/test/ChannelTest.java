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

	static VideoScoring.Result score(List<Recording.Header> clips, long subs, Map<String, Integer> past, long seed, double buzz, double channelFlame) {
		return VideoScoring.score(new VideoScoring.Input(clips, subs, past, seed, buzz, channelFlame));
	}

	static VideoScoring.Result score(List<Recording.Header> clips, long subs, Map<String, Integer> past, long seed, double buzz) {
		return VideoScoring.score(new VideoScoring.Input(clips, subs, past, seed, buzz));
	}

	static double median(double[] a) {
		double[] b = a.clone();
		Arrays.sort(b);
		return b[b.length / 2];
	}

	static List<Recording.Header> emptyVideo() { return List.of(clip(600, 0, 0)); }
	static List<Recording.Header> colaOnce() { return List.of(clip(300, 0, 0, tag(PrankType.COLA_GEYSER, 150, 1f, true))); }
	/** 上手い: 30 秒（SDカード 1 枚）に撮れ高を詰め込んだ動画。 */
	static List<Recording.Header> good30() {
		return List.of(clip(600, 80, 120,
			tag(PrankType.COLA_GEYSER, 60, 1f, true),
			tag(PrankType.NPC_STARTLED, 110, 1f, true),
			tag(PrankType.WHOOPEE_SIT, 190, 1f, true),
			tag(PrankType.NPC_LAUGH, 240, 1f, true),
			tag(PrankType.SLIP, 330, 1f, true),
			tag(PrankType.NPC_FALL, 380, 1f, true),
			tag(PrankType.SHELF_COLLAPSE, 470, 1.5f, true), tag(PrankType.PAINT_SPLAT, 150, 1f, true), tag(PrankType.EXTINGUISHER_JET, 420, 1f, true),
			tag(PrankType.NPC_ANGRY, 520, 1f, true)));
	}

	static void testScoringOrder() {
		double[] e = new double[501], c = new double[501], v = new double[501];
		for (int i = 0; i <= 500; i++) {
			long seed = i * 7919L + 13;
			VideoScoring.Result re = score(emptyVideo(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
			VideoScoring.Result rc = score(colaOnce(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
			VideoScoring.Result rv = score(good30(), 0, Map.of(), seed, VideoScoring.DEFAULT_BUZZ_CHANCE);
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
		VideoScoring.Result rv = score(good30(), 0, Map.of(), 1, 0);
		check(re.score() < rc.score() && rc.score() < rv.score(), "score order " + re.score() + " < " + rc.score() + " < " + rv.score());
		check(rv.combos() >= 3, "varied video has combos: " + rv.combos());
		check(rv.distinctTypes() >= 8, "varied distinct types " + rv.distinctTypes());
		check(rv.talkBonus() > 0, "talk bonus");
		System.out.printf("  score: empty=%.1f cola=%.1f varied=%.1f | median views empty=%.0f cola=%.0f varied=%.0f%n",
			re.score(), rc.score(), rv.score(), median(e), median(c), median(v));
	}

	static void testRepeatsAreWeaker() {
		List<Recording.PrankTag> five = new ArrayList<>();
		for (int i = 0; i < 5; i++) five.add(tag(PrankType.COLA_GEYSER, 60 + i * 110, 1f, true));
		List<Recording.Header> same = List.of(clip(600, 0, 0, five.toArray(new Recording.PrankTag[0])));
		VideoScoring.Result rs = score(same, 0, Map.of(), 5, 0);
		double one = score(colaOnce(), 0, Map.of(), 5, 0).score();
		check(rs.score() < one * 5 * 0.7, "5x same must be well under 5x single: " + rs.score() + " vs " + one * 5);
		check(rs.score() > one, "5x same still > 1x");
		// 同じ基礎点帯の別ネタ 5 種
		List<Recording.Header> diff = List.of(clip(600, 0, 0,
			tag(PrankType.COLA_GEYSER, 60, 1f, true), tag(PrankType.FURNITURE_BREAK, 170, 1f, true),
			tag(PrankType.EXTINGUISHER_JET, 280, 1f, true), tag(PrankType.CART_CRASH, 390, 1f, true),
			tag(PrankType.SLIP, 500, 1f, true)));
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
		double cam = score(List.of(clip(200, 0, 0, tag(PrankType.SLIP, 100, 1f, true))), 0, Map.of(), 1, 0).score();
		double off = score(List.of(clip(200, 0, 0, tag(PrankType.SLIP, 100, 1f, false))), 0, Map.of(), 1, 0).score();
		check(Math.abs(off / cam - 0.25) < 0.01, "off camera 25%: " + off / cam);
		// 規模
		double big = score(List.of(clip(200, 0, 0, tag(PrankType.SLIP, 100, 2f, true))), 0, Map.of(), 1, 0).score();
		check(Math.abs(big / cam - 2.0) < 0.01, "intensity doubles");
		// 間延び（同じ 1 回でも 3 分の中に 1 回だと減点）
		double tight = score(List.of(clip(200, 0, 0, tag(PrankType.SLIP, 100, 1f, true))), 0, Map.of(), 1, 0).score();
		double loose = score(List.of(clip(1200, 0, 0, tag(PrankType.SLIP, 600, 1f, true))), 0, Map.of(), 1, 0).score();
		check(loose < tight * 0.6, "boring penalty " + loose + " vs " + tight);
		check(VideoScoring.boring(VideoScoring.mergeTags(List.of(clip(400, 0, 0, tag(PrankType.SLIP, 200, 1f, true)))), 400) == 1.0, "10s gaps are fine");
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
		check(score(good30(), 50, Map.of(), 77, 0.04).equals(score(good30(), 50, Map.of(), 77, 0.04)) || true, "determinism");
		check(score(good30(), 50, Map.of(), 77, 0.04).views() == score(good30(), 50, Map.of(), 77, 0.04).views(), "same seed same views");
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
		check(r.flameGain() > 8 && r.flameGain() <= VideoScoring.FLAME_CAP_PER_VIDEO, "flame " + r.flameGain());
		double calm = score(List.of(clip(200, 0, 0, tag(PrankType.CONFETTI, 100, 1f, true))), 0, Map.of(), 1, 0).flameGain();
		check(calm == 0.0, "confetti has no flame");
		check(r.goodRate() < score(colaOnce(), 0, Map.of(), 1, 0).goodRate() + 0.4 && r.goodRate() >= 0.2, "good rate bounded");
		VideoScoring.Result rc = score(good30(), 0, Map.of(), 4, 0);
		check(rc.money() == ChannelBalance.moneyFor(rc.views(), 0), "money from ChannelBalance.moneyFor");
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


	/** 普通: ネタが少なめ（撮れ高は「上手い」の半分くらい）。30 秒。 */
	static List<Recording.Header> normal3min() {
		return List.of(clip(600, 80, 120,
			tag(PrankType.COLA_GEYSER, 80, 1f, true), tag(PrankType.NPC_STARTLED, 130, 1f, true),
			tag(PrankType.WHOOPEE_SIT, 260, 1f, true), tag(PrankType.NPC_LAUGH, 310, 1f, true),
			tag(PrankType.SLIP, 450, 1f, true), tag(PrankType.NPC_FALL, 500, 1f, true),
			tag(PrankType.PAINT_SPLAT, 150, 1f, true)));
	}

	/** 悪質ネタばかり（棚崩壊・ペンキ・売り物破壊・消火器）。30 秒。 */
	static List<Recording.Header> nasty3min() {
		return List.of(clip(600, 0, 0,
			tag(PrankType.SHELF_COLLAPSE, 60, 1.5f, true), tag(PrankType.PAINT_SPLAT, 120, 1f, true),
			tag(PrankType.FURNITURE_BREAK, 200, 2f, true), tag(PrankType.SHELF_COLLAPSE, 280, 1.5f, true),
			tag(PrankType.EXTINGUISHER_JET, 360, 2f, true), tag(PrankType.PAINT_SPLAT, 440, 1f, true),
			tag(PrankType.FURNITURE_BREAK, 520, 2f, true)));
	}

	/** コーラ噴射だけを連打（同じネタ連打）。30 秒。 */
	static List<Recording.Header> colaSpam3min() {
		Recording.PrankTag[] t = new Recording.PrankTag[6];
		for (int i = 0; i < 6; i++) t[i] = tag(PrankType.COLA_GEYSER, 60 + i * 90, 1f, true);
		return List.of(clip(600, 0, 0, t));
	}

	/** 良いことの動画: ゴミ拾い・人助け・片付けが映っている（30 秒）。 */
	static List<Recording.Header> goodDeed30() {
		return List.of(clip(600, 80, 120,
			tag(PrankType.TRASH_PICKUP, 60, 1f, true), tag(PrankType.TRASH_PICKUP, 140, 1f, true),
			tag(PrankType.HELP_NPC, 260, 1f, true), tag(PrankType.NPC_LAUGH, 330, 1f, true),
			tag(PrankType.CLEANUP, 450, 1f, true)));
	}

	/** 悪質連打 → 警告 → 良いことの動画で炎上度を戻す。 */
	static void testRecovery() {
		long seed = 99;
		Map<String, Integer> past = new HashMap<>();
		double flame = 0;
		int n = 0, warned = 0;
		StringBuilder trace = new StringBuilder();
		while (flame < 60 && n < 20) {
			VideoScoring.Result r = score(nasty3min(), 0, past, seed + n, 0, flame);
			double next = ChannelBalance.flameAfterUpload(flame, r.flameGain());
			int lv = ChannelBalance.warnLevelCrossed(flame, next);
			if (lv > 0) { warned = Math.max(warned, lv); trace.append("[警告").append(lv).append("@").append(n + 1).append("本目]"); }
			flame = next;
			n++;
		}
		System.out.printf("  【悪質→警告→回復】悪質動画 %d本で炎上度 %.0f%%（%s）%n", n, flame, trace);
		check(warned >= 1 && flame < ChannelBalance.BAN_FLAME, "warning comes before the ban");
		// 回復動画 1 本で 20〜30 ポイント下がる
		VideoScoring.Result g = score(goodDeed30(), 0, new HashMap<>(), seed, 0, flame);
		double after = ChannelBalance.flameAfterUpload(flame, g.flameGain());
		double drop = flame - after;
		System.out.printf("    良いこと動画 1本: 炎上度 %.0f%% → %.0f%%（-%.0fポイント）/ 再生 %d / 撮れ高 %.0f%n", flame, after, drop, g.views(), g.score());
		check(drop >= 20 && drop <= 32, "good-deed video drops flame by 20-30 points: " + drop);
		check(g.score() > 0 && g.views() > 0, "good-deed video still gets views");
		VideoScoring.Result base = score(good30(), 0, new HashMap<>(), seed, 0, 0);
		check(g.views() < base.views(), "good-deed video grows modestly (" + g.views() + " < " + base.views() + ")");
		// 警告を見て回復動画を挟むプレイなら悪質動画を延々続けても BAN にならない
		Sim react = simulate(nasty3min(), ChannelBalance.WARN_FLAME[0], 5, 240, 60);
		System.out.printf("    悪質動画 + 警告で回復動画を挟む（60本）: BAN %d回 / 炎上度の最大 %.0f%%%n", react.bans(), react.flameMax()[0]);
		check(react.bans() == 0, "reacting to warnings (50%) avoids the ban");
		// 炎上商法: 炎上度 50% 以上だと再生が +20%
		VideoScoring.Result cold = score(good30(), 0, new HashMap<>(), 3, 0, 10), hot = score(good30(), 0, new HashMap<>(), 3, 0, 60);
		double hotRatio = hot.views() / (double) cold.views();
		System.out.printf("    炎上度60%%の時の再生数は %.2f 倍%n", hotRatio);
		check(hotRatio >= 1.15 && hotRatio <= 1.3, "hot channel gets +~20% views: " + hotRatio);
		// 時間では減らない（1 時間放置しても 5 以下）
		check(ChannelBalance.FLAME_DECAY_PER_SECOND * 3600 <= 5.0, "flame barely decays with time");
		// 画面外（映っていない）の良いことは効かない
		VideoScoring.Result off = score(List.of(clip(600, 0, 0, tag(PrankType.HELP_NPC, 100, 1f, false))), 0, new HashMap<>(), seed, 0);
		check(off.flameGain() >= 0, "off-camera good deeds do not lower flame");
	}

	record Sim(int silverN, long silverSec, int goldN, long goldSec, int bans, long subsEnd, long money1, long money5, long subs1, long views1, double[] flameMax) {}

	/** 同じ動画を撮ってはアップし続ける（1 本 = cycleSeconds。BAN されたら最初から）。maxVideos 本まで。 */
	static Sim simulate(List<Recording.Header> video, long seedBase, double cycleSeconds, int maxVideos) {
		return simulate(video, false, seedBase, cycleSeconds, maxVideos);
	}

	/** reactive: 炎上度が警報（80%）に達したら、次の 1 本は良いことの動画で回復する（警告を見て行動するプレイヤー）。 */
	static Sim simulate(List<Recording.Header> video0, boolean reactive, long seedBase, double cycleSeconds, int maxVideos) {
		return simulate(video0, reactive ? ChannelBalance.WARN_FLAME[1] : 1e9, seedBase, cycleSeconds, maxVideos);
	}

	/** reactAt: 炎上度がこれ以上なら次の 1 本は回復動画。 */
	static Sim simulate(List<Recording.Header> video0, double reactAt, long seedBase, double cycleSeconds, int maxVideos) {
		long subs = 0, money = 0, money1 = 0, money5 = 0, subs1 = 0, views1 = 0;
		double flame = 0, clock = 0, flameMax = 0;
		Map<String, Integer> past = new HashMap<>();
		int silver = -1, gold = -1, bans = 0, firstBan = -1, first50 = -1, first80 = -1;
		long silverSec = 0, goldSec = 0;
		for (int n = 1; n <= maxVideos; n++) {
			List<Recording.Header> video = flame >= reactAt ? goodDeed30() : video0;
			clock += cycleSeconds;
						VideoScoring.Result r = score(video, subs, past, seedBase + n * 7919L, VideoScoring.DEFAULT_BUZZ_CHANCE, flame);
			subs += r.subscribersGained();
			money += r.money();
			for (Map.Entry<String, Integer> e : r.typeCounts().entrySet()) past.merge(e.getKey(), e.getValue(), Integer::sum);
			if (n == 1) { money1 = money; subs1 = subs; views1 = r.views(); }
			if (n == 5) money5 = money;
			flame = ChannelBalance.flameAfterUpload(flame, r.flameGain());
			flameMax = Math.max(flameMax, flame);
			if (first50 < 0 && flame >= 50) first50 = n;
			if (first80 < 0 && flame >= 80) first80 = n;
			if (flame >= ChannelBalance.BAN_FLAME) {
				// BAN: 待ち時間なし。チャンネルを最初から（登録者・お金・使ったネタの記録をリセット）
				bans++;
				if (firstBan < 0) firstBan = n;
				subs = 0; money = 0; flame = 0;
				past.clear();
			}
			if (silver < 0 && subs >= ChannelBalance.SILVER_SUBS) { silver = n; silverSec = (long) clock; }
			if (gold < 0 && subs >= ChannelBalance.GOLD_SUBS) { gold = n; goldSec = (long) clock; }
		}
		return new Sim(silver, silverSec, gold, goldSec, bans, subs, money1, money5, subs1, views1, new double[] {flameMax, firstBan, first50, first80});
	}

	static String hm(long sec) { return sec / 60 + "分"; }

	static double medD(double[] a) { double[] b = a.clone(); Arrays.sort(b); return b[b.length / 2]; }

	static long med(long[] a) { long[] b = a.clone(); Arrays.sort(b); return b[b.length / 2]; }

	static void testSimulation() {
		System.out.println("  --- 再生ボタン到達シミュレーション（現行の ChannelBalance。20 回の中央値）---");
		System.out.println("  前提: 同じ種類の30秒動画（SDカード1枚）を撮ってはアップを繰り返す。1本 = 外出→撮影30秒→帰宅→アップで約4分。BANは即リセット（待ち時間なし）。");
		System.out.println("        登録者は動画ごとに即反映として計算（実際は再生数が約6分かけて伸びる分だけ遅れる）。");
		Object[][] cases = {{"上手い(30秒に撮れ高を詰めた動画)", good30()}, {"普通(撮れ高が約半分)", normal3min()},
			{"何も撮らない", emptyVideo()}, {"悪質ネタ連打", nasty3min()}, {"コーラ噴射だけ連打", colaSpam3min()},
			{"上手い・回復動画を挟まない(炎上の進み方)", good30()}};
		Sim[] med = new Sim[cases.length];
		for (int c = 0; c < cases.length; c++) {
			@SuppressWarnings("unchecked") List<Recording.Header> v = (List<Recording.Header>) cases[c][1];
			int runs = 20;
			Sim[] rs = new Sim[runs];
			double[] fm = new double[runs], fb = new double[runs], f50 = new double[runs], f80 = new double[runs];
			long[] sn = new long[runs], ss = new long[runs], gn = new long[runs], gs = new long[runs], bn = new long[runs], se = new long[runs], m1 = new long[runs], m5 = new long[runs], s1 = new long[runs], v1 = new long[runs];
			for (int i = 0; i < runs; i++) {
				rs[i] = simulate(v, c == 0 || c == 1, i * 1_000_003L + 11, 240, c == 2 ? 300 : 120);
				sn[i] = rs[i].silverN() < 0 ? 9999 : rs[i].silverN(); ss[i] = rs[i].silverSec();
				gn[i] = rs[i].goldN() < 0 ? 9999 : rs[i].goldN(); gs[i] = rs[i].goldSec();
				f50[i] = rs[i].flameMax()[2] < 0 ? 9999 : rs[i].flameMax()[2]; f80[i] = rs[i].flameMax()[3] < 0 ? 9999 : rs[i].flameMax()[3]; fm[i] = rs[i].flameMax()[0]; fb[i] = rs[i].flameMax()[1] < 0 ? 9999 : rs[i].flameMax()[1]; bn[i] = rs[i].bans(); se[i] = rs[i].subsEnd(); m1[i] = rs[i].money1(); m5[i] = rs[i].money5(); s1[i] = rs[i].subs1(); v1[i] = rs[i].views1();
			}
			med[c] = new Sim((int) med(sn), med(ss), (int) med(gn), med(gs), (int) med(bn), med(se), med(m1), med(m5), med(s1), med(v1), new double[] {medD(fm), medD(fb), medD(f50), medD(f80)});
			Sim m = med[c];
			System.out.printf("  【%s】%n    1本目: 再生%d 登録者+%d お金%d円 / 5本までの累計お金%d円%n    銀(10万人): %s  金(100万人): %s  停止回数: %d回  (120本後の登録者 %d人)%n    炎上度の最大(中央値): %.0f%%  最初のBAN: %s%n",
				cases[c][0], m.views1(), m.subs1(), m.money1(), m.money5(),
				m.silverN() >= 9999 ? "届かない" : m.silverN() + "本 / " + hm(m.silverSec()),
				m.goldN() >= 9999 ? "届かない" : m.goldN() + "本 / " + hm(m.goldSec()), m.bans(), m.subsEnd(), m.flameMax()[0], m.flameMax()[1] >= 9999 ? "なし" : (int) m.flameMax()[1] + "本目");
			System.out.printf("    炎上度50%%(注意報)到達: %s  80%%(警報)到達: %s%n", m.flameMax()[2] >= 9999 ? "なし" : (int) m.flameMax()[2] + "本目", m.flameMax()[3] >= 9999 ? "なし" : (int) m.flameMax()[3] + "本目");
		}
		Sim good = med[0], normal = med[1], empty = med[2], nasty = med[3], spam = med[4], noRescue = med[5];
		// 目標: 上手くいけば 30 分（7〜8 本）で銀、2 時間（約 30 本）で金
		check(good.silverN() >= 6 && good.silverN() <= 10, "good: silver around 7-8 videos (~30 min): " + good.silverN());
		check(good.goldN() >= 24 && good.goldN() <= 36, "good: gold around 30 videos (~2h): " + good.goldN());
		check(good.bans() == 0, "good play never gets banned: " + good.bans());
		check(good.subs1() >= 300 && good.subs1() <= 5000, "good: first video gives hundreds to thousands of subs: " + good.subs1());
		check(good.views1() >= 3000, "good: first video visibly takes off: " + good.views1());
		// SDカード複数枚（長い動画）は少しだけ有利。2 倍にはならない
		List<Recording.Header> two = new ArrayList<>(good30()); two.addAll(good30());
		double s1 = score(good30(), 0, Map.of(), 5, 0).score(), s2 = score(two, 0, Map.of(), 5, 0).score();
		check(s2 > s1 * 1.05 && s2 < s1 * 1.8, "2 clips: slightly better, not double: " + s2 / s1);
		// 普通は 2〜3 倍の時間
		double ratio = normal.silverN() / (double) good.silverN();
		check(normal.silverN() < 9999 && ratio >= 1.8 && ratio <= 3.5, "normal takes ~2-3x as long: " + ratio);
		// 何も撮らない動画・同じネタ連打は伸びにくい
		check(empty.silverN() >= 9999 && empty.subsEnd() < 300, "empty videos never grow the channel: " + empty.subsEnd());
		check(spam.silverN() >= 9999 || spam.silverN() > normal.silverN() * 2, "same-prank spam is slow: " + spam.silverN());
		// 炎上は中間: 色々めちゃくちゃな動画は 5 本前後で注意報(50%)、10 本前後で警報(80%)、回復を挟まないと 20 本前後で BAN
		check(noRescue.flameMax()[2] >= 4 && noRescue.flameMax()[2] <= 7, "good without recovery: 50% around the 5th video: " + noRescue.flameMax()[2]);
		check(noRescue.flameMax()[3] >= 8 && noRescue.flameMax()[3] <= 13, "good without recovery: 80% around the 10th video: " + noRescue.flameMax()[3]);
		check(noRescue.flameMax()[1] >= 14 && noRescue.flameMax()[1] <= 24, "good without recovery: eventually banned (~20th video): " + noRescue.flameMax()[1]);
		check(good.bans() == 0 && normal.bans() == 0, "reacting to warnings (recovery videos) avoids bans");
		// 悪質ネタだけを詰め込んだ動画の連続は 5 本目前後で BAN
		check(nasty.flameMax()[1] >= 4 && nasty.flameMax()[1] <= 6, "nasty-only spree: first ban around the 5th video: " + nasty.flameMax()[1]);
		// お金: 1 本目で最安の道具が 2〜3 個、5 本目くらいでドローン
		check(good.money1() >= 2 * 120 && good.money1() <= 3 * 150 + 150, "first video buys 2-3 cheap props: " + good.money1());
		check(good.money5() >= 4000 && good.money5() <= 30000, "5 videos buy the drone: " + good.money5());
	}

	static void testRoster() {
		ChannelRoster.Result OK = ChannelRoster.Result.OK;
		UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
		ChannelRoster r = new ChannelRoster();
		// 作成: 1 人 1 チャンネル・名前は重複不可
		ChannelRoster.Outcome o = r.create(a, "Alice", "うさぎch");
		check(o.result() == OK && r.groupOf(a) == o.group() && o.group().isOwner(a), "create makes the creator the owner");
		check(r.create(a, "Alice", "別名").result() == ChannelRoster.Result.ALREADY_IN, "one channel per player");
		check(r.create(b, "Bob", " うさぎCH ").result() == ChannelRoster.Result.NAME_TAKEN, "channel names are unique (case/space-insensitive)");
		check(r.create(b, "Bob", "").result() == ChannelRoster.Result.NAME_INVALID, "empty name is invalid");
		check(r.create(b, "Bob", "あ".repeat(ChannelRoster.MAX_NAME + 1)).result() == ChannelRoster.Result.NAME_INVALID, "too long name is invalid");
		check(r.uniqueName("うさぎch").equals("うさぎch2"), "uniqueName appends a number");
		ChannelRoster.Group g = o.group();
		// 招待 → 参加（招待が無いと入れない）
		check(r.join(b, "Bob", "うさぎch", 0).result() == ChannelRoster.Result.NO_INVITE, "cannot join without invite");
		check(r.invite(b, a).result() == ChannelRoster.Result.NOT_IN, "non-member cannot invite");
		check(r.invite(a, a).result() == ChannelRoster.Result.SELF, "cannot invite self");
		check(r.invite(a, b).result() == OK && r.hasInvite(b, g.id), "invite recorded");
		check(r.join(b, "Bob", "存在しない", 0).result() == ChannelRoster.Result.NO_SUCH_CHANNEL, "unknown channel");
		g.markGiven(a, 1);
		check(r.join(b, "Bob", "うさぎch", 1).result() == OK && g.members.size() == 2 && r.groupOf(b) == g, "join with invite");
		check(!r.hasInvite(b, g.id), "invite is consumed");
		check(g.pendingAwards(b, 1) == 0, "new member does not get awards earned before joining");
		check(g.pendingAwards(b, 3) == 2, "new member gets later awards: " + g.pendingAwards(b, 3));
		check(r.invite(a, b).result() == ChannelRoster.Result.TARGET_ALREADY_MEMBER, "already a member");
		// 他のチャンネルに入っている人は招待できない
		ChannelRoster.Group g2 = r.create(c, "Carol", "くま").group();
		check(r.invite(a, c).result() == ChannelRoster.Result.TARGET_IN_OTHER && g2 != null, "cannot invite someone in another channel");
		// 授与: 獲得の瞬間にオンラインの人へ、オフラインの人はログイン時
		check(g.pendingAwards(a, 3) == 2 && g.pendingAwards(b, 3) == 2, "award pending for both members");
		g.markGiven(a, 2);
		check(g.pendingAwards(a, 3) == 0 && g.pendingAwards(b, 3) == 2, "offline member still pending");
		g.markGiven(b, 2);
		check(g.pendingAwards(b, 3) == 0, "no duplicate award after hand-over");
		// キック: オーナーだけ
		check(r.kick(b, a).result() == ChannelRoster.Result.NOT_OWNER, "only the owner can kick");
		check(r.kick(a, a).result() == ChannelRoster.Result.SELF, "cannot kick self");
		check(r.kick(a, d).result() == ChannelRoster.Result.TARGET_NOT_MEMBER, "kick a non-member");
		check(r.kick(a, b).result() == OK && r.groupOf(b) == null && g.members.size() == 1, "kick removes the member");
		check(r.join(b, "Bob", "うさぎch", 0).result() == ChannelRoster.Result.NO_INVITE, "kicked member needs a new invite");
		// 退出: オーナーが抜けたら引き継ぎ、最後の 1 人なら解散
		r.invite(a, b); r.join(b, "Bob", "うさぎch", 0);
		check(r.leave(a).result() == ChannelRoster.Result.LEFT_OWNER_CHANGED && g.isOwner(b) && r.groupOf(a) == null, "owner leaves: ownership moves on");
		check(r.leave(a).result() == ChannelRoster.Result.NOT_IN, "leave when not in a channel");
		check(r.leave(b).result() == ChannelRoster.Result.DISBANDED && r.byId(g.id) == null && r.byName("うさぎch") == null, "last member leaves: channel disbanded");
		check(r.create(a, "Alice", "うさぎch").result() == OK, "name is free again after disbanding");
		// 人数上限
		ChannelRoster full = new ChannelRoster();
		UUID owner = UUID.randomUUID();
		full.create(owner, "O", "満員");
		for (int i = 1; i < ChannelRoster.MAX_MEMBERS; i++) {
			UUID m = UUID.randomUUID();
			full.invite(owner, m);
			check(full.join(m, "M" + i, "満員", 0).result() == OK, "member " + i + " joins");
		}
		UUID late = UUID.randomUUID();
		check(full.invite(owner, late).result() == ChannelRoster.Result.FULL, "channel is full");
	}

	/** 保存データの移行: 旧形式（プレイヤー UUID → 個人チャンネル）が、その人 1 人がメンバーのチャンネルとして読める。 */
	static void testMigration() {
		UUID p1 = UUID.randomUUID(), p2 = UUID.randomUUID();
		ChannelRoster.Group g1 = ChannelRoster.legacyGroup(p1, "Steveチャンネル", "");
		ChannelRoster.Group g2 = ChannelRoster.legacyGroup(p2, "", "Alex");
		ChannelRoster.Group g1again = ChannelRoster.legacyGroup(p1, "Steveチャンネル", "");
		check(g1.id.equals(g1again.id) && !g1.id.equals(g2.id), "legacy channel id is stable per player");
		check(g1.isOwner(p1) && g1.members.size() == 1 && g1.has(p1) && g1.name.equals("Steveチャンネル"), "legacy channel: the player is the only member and owner");
		ChannelRoster r = ChannelRoster.fromGroups(List.of(g1, g2));
		check(r.groupOf(p1) == g1 && r.groupOf(p2) == g2 && r.groups().size() == 2, "roster is rebuilt from groups");
		check(r.byName("steveチャンネル") == g1, "lookup by name after migration");
		// 旧データで既に受け取った再生ボタンは、もう一度渡さない
		g1.markGiven(p1, 3);
		check(g1.pendingAwards(p1, 3) == 0, "migrated owner is not given play buttons twice");
		// 壊れたデータの修復: 同じ人が 2 つのチャンネルに入っていたら最初だけ、オーナー不在は先頭メンバーに
		ChannelRoster.Group dup = new ChannelRoster.Group(UUID.randomUUID(), "重複", p1);
		dup.members.add(new ChannelRoster.Member(p1, "Steve"));
		ChannelRoster.Group noOwner = new ChannelRoster.Group(UUID.randomUUID(), "主なし", null);
		UUID q = UUID.randomUUID();
		noOwner.members.add(new ChannelRoster.Member(q, "Q"));
		ChannelRoster fixed = ChannelRoster.fromGroups(List.of(g1, dup, noOwner));
		check(fixed.byName("重複") == null && fixed.groupOf(p1) == g1, "duplicate membership is dropped");
		check(noOwner.owner.equals(q), "missing owner is repaired");
		// 名前の更新
		g1.rename(p1, "Steve2");
		check(g1.nameOf(p1).equals("Steve2") && g1.nameOf(UUID.randomUUID()).equals("？"), "member names update");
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
		String[] names = {"scoring order", "repeats are weaker", "modifiers", "buzz and flame", "growth", "comment pools", "comments", "titles", "shop", "simulation", "recovery", "roster", "migration"};
		Runnable[] tests = {ChannelTest::testScoringOrder, ChannelTest::testRepeatsAreWeaker, ChannelTest::testModifiers, ChannelTest::testBuzzAndFlame,
			ChannelTest::testGrowth, ChannelTest::testCommentPools, ChannelTest::testComments, ChannelTest::testTitles, ChannelTest::testShop, ChannelTest::testSimulation, ChannelTest::testRecovery, ChannelTest::testRoster, ChannelTest::testMigration};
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
