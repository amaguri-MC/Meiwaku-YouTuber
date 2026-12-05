package dev.meiwaku.npc.logic;

import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * NPC のセリフ表（MC 非依存）。役 x 反応ごとに「共通のセリフ + 役専用のセリフ」を合わせて必ず5個以上になる。
 */
public final class NpcLines {
	private static final Map<Reaction, String[]> GENERIC = new EnumMap<>(Reaction.class);
	private static final Map<NpcRole, Map<Reaction, String[]>> SPECIFIC = new EnumMap<>(NpcRole.class);

	private static void g(Reaction r, String... lines) { GENERIC.put(r, lines); }

	private static void s(NpcRole role, Reaction r, String... lines) {
		SPECIFIC.computeIfAbsent(role, k -> new EnumMap<>(Reaction.class)).put(r, lines);
	}

	static {
		g(Reaction.STARTLED, "うわっ！", "きゃっ！", "えっ!?", "びっくりした！", "な、なに!?", "ひゃあっ！");
		g(Reaction.EMBARRASSED, "ち、違う！今のは…", "ち、違うんです！", "聞かなかったことに…！", "見ないでぇ…", "は、恥ずかしい…", "こ、これは事故で…！");
		g(Reaction.LAUGH, "wwww", "あはははは！", "ぷっ…ww", "くすくす…", "ちょ、笑うwww", "ウケるwww");
		g(Reaction.ANGRY, "ちょっと！何してるんですか！", "いい加減にして！", "やめなさい！", "ふざけないで！", "なにやってんの！", "迷惑です！");
		g(Reaction.CHASE, "待てー！", "逃がさないぞ！", "止まりなさい！", "こらー！待ちなさい！", "そこのあなた！止まって！", "走って逃げても無駄ですよ！");
		g(Reaction.SCOLD, "廊下は走らない！", "人の迷惑を考えなさい！", "ちゃんと聞きなさい！", "いつまで騒いでるの！", "やっていいことと悪いことが…！", "そこに立ちなさい！");
		g(Reaction.CALL_SECURITY, "警備員さん、来てください！", "こちら売り場、不審者です！", "応援お願いします！", "至急お願いします！", "迷惑客がいます！", "警備室、聞こえますか！");
		g(Reaction.SLIP_FALL, "いてて…", "うわあっ！", "ずるっ！", "ぎゃんっ！", "いたっ！", "ひえぇ…転んだ…");
		g(Reaction.FLEE, "ひぃっ！", "逃げろー！", "こっち来ないで！", "助けてぇ！", "ここは危ない！", "きゃー！");

		s(NpcRole.CLERK, Reaction.STARTLED, "いらっしゃいま…うわっ！", "お、お客様!?");
		s(NpcRole.CLERK, Reaction.ANGRY, "お客様！困ります！", "商品に触らないでください！", "店内ではお静かに！");
		s(NpcRole.CLERK, Reaction.CHASE, "お客様ー！お待ちくださーい！", "万引きじゃなくても逃がしません！");
		s(NpcRole.CLERK, Reaction.CALL_SECURITY, "警備員さん！お客様が暴れてます！", "店長…いや警備室！至急！");
		s(NpcRole.CLERK, Reaction.SLIP_FALL, "商品が…っ！いてて…");
		s(NpcRole.CLERK, Reaction.LAUGH, "ぷふっ…接客中なのに…www");

		s(NpcRole.SECURITY, Reaction.STARTLED, "何事だ！", "む!? 今の音は！");
		s(NpcRole.SECURITY, Reaction.ANGRY, "そこ！何をしている！", "警備員として見過ごせん！", "ここでの迷惑行為は禁止だ！");
		s(NpcRole.SECURITY, Reaction.CHASE, "確保する！止まれ！", "待て！そこの迷惑系！", "了解、追跡開始！");
		s(NpcRole.SECURITY, Reaction.LAUGH, "ふっ…いかんいかん", "（笑いをこらえている）");
		s(NpcRole.SECURITY, Reaction.SCOLD, "…少し話を聞こうか");
		s(NpcRole.SECURITY, Reaction.FLEE, "ぜ、戦略的撤退だ！");

		s(NpcRole.FURNITURE_STAFF, Reaction.STARTLED, "展示品がー！", "いらっしゃいま…えっ!?");
		s(NpcRole.FURNITURE_STAFF, Reaction.ANGRY, "売り物ですよ！", "お客様！それは展示品です！", "ベッドの上で跳ねないでー！");
		s(NpcRole.FURNITURE_STAFF, Reaction.CHASE, "展示品に触らないでー！", "弁償してくださーい！");
		s(NpcRole.FURNITURE_STAFF, Reaction.CALL_SECURITY, "家具売り場です！暴れてるお客様が！");

		s(NpcRole.OFFICE_WORKER, Reaction.STARTLED, "ひっ、部長…じゃない！", "コピー機が爆発したかと…");
		s(NpcRole.OFFICE_WORKER, Reaction.LAUGH, "ぶふっww 仕事中なのにwww", "やばいwww 笑ったらバレるwww");
		s(NpcRole.OFFICE_WORKER, Reaction.EMBARRASSED, "見てないフリ見てないフリ…");
		s(NpcRole.OFFICE_WORKER, Reaction.ANGRY, "仕事の邪魔です！", "今日中の資料なんですよ！");
		s(NpcRole.OFFICE_WORKER, Reaction.FLEE, "定時退社しまーす！");

		s(NpcRole.BOSS, Reaction.ANGRY, "君ぃ！何をしとるんだ！", "会社の恥だ！", "始末書だ！始末書！");
		s(NpcRole.BOSS, Reaction.STARTLED, "なっ、何事だ！", "ぬおっ!?");
		s(NpcRole.BOSS, Reaction.LAUGH, "ガハハハ！", "わっはっは！");
		s(NpcRole.BOSS, Reaction.EMBARRASSED, "ゴホン！今のは気のせいだ！", "わ、私じゃないぞ！");
		s(NpcRole.BOSS, Reaction.SCOLD, "君ぃ、そこに座りなさい！");

		s(NpcRole.TEACHER, Reaction.SCOLD, "廊下は走らない！", "静かにしなさい！", "先生の話を聞きなさい！", "お家の人に連絡しますよ！", "悪ふざけは許しません！");
		s(NpcRole.TEACHER, Reaction.ANGRY, "こらっ！やめなさい！", "先生、怒りますよ！");
		s(NpcRole.TEACHER, Reaction.STARTLED, "きゃっ！先生びっくり！");
		s(NpcRole.TEACHER, Reaction.LAUGH, "ふふっ…いけないいけない");
		s(NpcRole.TEACHER, Reaction.EMBARRASSED, "せ、先生は何もしてません！");

		s(NpcRole.PRINCIPAL, Reaction.SCOLD, "教頭として見過ごせません！", "校長先生に報告しますよ！", "職員会議モノですよ！", "廊下を走るんじゃない！");
		s(NpcRole.PRINCIPAL, Reaction.ANGRY, "何ですかこれは！", "け、けしからん！");
		s(NpcRole.PRINCIPAL, Reaction.STARTLED, "おおっ!?", "ぬわっ！");
		s(NpcRole.PRINCIPAL, Reaction.EMBARRASSED, "オホン！ち、違いますぞ！");
		s(NpcRole.PRINCIPAL, Reaction.LAUGH, "ほっほっほ！", "…ごほん、失礼");

		s(NpcRole.SHOPPER, Reaction.STARTLED, "え、なに？撮影？", "ちょっと！ビックリするでしょ！");
		s(NpcRole.SHOPPER, Reaction.LAUGH, "何あれwww", "動画撮ってるwww");
		s(NpcRole.SHOPPER, Reaction.FLEE, "怖い怖い！", "お会計まだなのにー！");
		s(NpcRole.SHOPPER, Reaction.ANGRY, "買い物の邪魔！");
		s(NpcRole.SHOPPER, Reaction.EMBARRASSED, "うそ、聞かれた…？");

		s(NpcRole.PEDESTRIAN, Reaction.STARTLED, "うおっ！危ない！", "なんだなんだ!?");
		s(NpcRole.PEDESTRIAN, Reaction.LAUGH, "YouTuberだwww", "ネタにされてるwww");
		s(NpcRole.PEDESTRIAN, Reaction.FLEE, "関わっちゃダメなやつだ！", "見なかったことにしよ…");
		s(NpcRole.PEDESTRIAN, Reaction.SLIP_FALL, "道で転ぶとか恥ずい…");
	}

	/** 役 x 反応のセリフ一覧（重複なし、5個以上）。 */
	public static List<String> pool(NpcRole role, Reaction reaction) {
		Set<String> set = new LinkedHashSet<>();
		Map<Reaction, String[]> sp = SPECIFIC.get(role);
		if (sp != null && sp.containsKey(reaction)) for (String l : sp.get(reaction)) set.add(l);
		for (String l : GENERIC.get(reaction)) set.add(l);
		return new ArrayList<>(set);
	}

	/** 役専用のセリフを優先して選ぶ（専用があれば 60%）。 */
	public static String pick(NpcRole role, Reaction reaction, Random rnd) {
		Map<Reaction, String[]> sp = SPECIFIC.get(role);
		if (sp != null && sp.containsKey(reaction) && rnd.nextFloat() < 0.6F) {
			String[] a = sp.get(reaction);
			return a[rnd.nextInt(a.length)];
		}
		String[] g = GENERIC.get(reaction);
		return g[rnd.nextInt(g.length)];
	}

	/** 説教の連続セリフ（先頭は役専用優先）。重複しない n 個。 */
	public static List<String> pickSeveral(NpcRole role, Reaction reaction, int n, Random rnd) {
		List<String> pool = pool(role, reaction);
		List<String> out = new ArrayList<>();
		while (out.size() < n && !pool.isEmpty()) out.add(pool.remove(rnd.nextInt(pool.size())));
		return out;
	}

	/** 捕まえた・見失った等の固定台詞。 */
	public static final String CAUGHT = "確保ー！";
	public static final String BANNED_NOTE = "このエリアは出禁だ！";
	public static final String LOST_TARGET = "くそっ、見失った…";
	public static final String CHASE_GIVEUP = "はぁ、はぁ…二度と来ないで…";
	public static final String CALM_DOWN = "ふぅ…";
	public static final String ESCORT_AFTER = "二度と来るなよ！";

	private NpcLines() {}
}
