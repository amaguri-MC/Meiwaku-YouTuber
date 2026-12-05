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

		// ---- 第2弾の役 ----
		s(NpcRole.CONVENIENCE_CLERK, Reaction.STARTLED, "いらっしゃいま…うわっ！", "ほ、ホットスナックが！");
		s(NpcRole.CONVENIENCE_CLERK, Reaction.ANGRY, "店内で騒がないでください！", "他のお客様の迷惑です！", "ドアで遊ばないで！");
		s(NpcRole.CONVENIENCE_CLERK, Reaction.CHASE, "お客さーん！待ってー！", "ワンオペなのにー！");
		s(NpcRole.CONVENIENCE_CLERK, Reaction.CALL_SECURITY, "警備員さん！コンビニです！", "ワンオペ限界です！至急！");
		s(NpcRole.CONVENIENCE_CLERK, Reaction.LAUGH, "ぷっ…深夜テンションwww");

		s(NpcRole.WAITER, Reaction.STARTLED, "お、お待たせし…うわっ！", "お皿が落ちるー！");
		s(NpcRole.WAITER, Reaction.ANGRY, "ボタン連打はやめてください！", "お客様、他のお客様のご迷惑です！", "ドリンクバーで遊ばないで！");
		s(NpcRole.WAITER, Reaction.CHASE, "お客様ー！お会計がまだですー！", "お待ちください、お客様ー！");
		s(NpcRole.WAITER, Reaction.CALL_SECURITY, "ファミレスです！暴れるお客様が！", "応援お願いします、ホールです！");
		s(NpcRole.WAITER, Reaction.SLIP_FALL, "お、お冷がぁ…！");

		s(NpcRole.LIBRARIAN, Reaction.SCOLD, "図書館ではお静かに！", "他の利用者の迷惑です！", "本は静かに読むものです！", "ここは図書館ですよ！", "出て行きなさい！");
		s(NpcRole.LIBRARIAN, Reaction.ANGRY, "しーっ！静かに！", "館内ではお静かに！", "音量メーターが赤ですよ！");
		s(NpcRole.LIBRARIAN, Reaction.STARTLED, "し、静かに…ひっ！", "本が落ちる！");
		s(NpcRole.LIBRARIAN, Reaction.EMBARRASSED, "つ、つい大声を…！");
		s(NpcRole.LIBRARIAN, Reaction.LAUGH, "ふふっ…しーっ…");

		s(NpcRole.STUDENT, Reaction.LAUGH, "先生に見つかるぞwww", "ウケるwww 動画撮ろうwww", "やばwww 神回www");
		s(NpcRole.STUDENT, Reaction.STARTLED, "うわ、びっくりした！", "先生来た!?");
		s(NpcRole.STUDENT, Reaction.EMBARRASSED, "え、みんな見てる…？", "は、恥ずかしい…");
		s(NpcRole.STUDENT, Reaction.ANGRY, "授業中なんですけど！", "うるさーい！");
		s(NpcRole.STUDENT, Reaction.FLEE, "先生ー！こいつですー！");
		s(NpcRole.STUDENT, Reaction.SLIP_FALL, "いってぇ！体育マットどこ！");

		s(NpcRole.PE_TEACHER, Reaction.SCOLD, "体育館は静かに使う！", "ふざけてると怪我するぞ！", "校庭10周行ってこい！", "ちゃんと準備運動しなさい！", "そこ！跳び箱で遊ぶな！");
		s(NpcRole.PE_TEACHER, Reaction.ANGRY, "こらぁ！何してる！", "ピーッ！やめなさい！");
		s(NpcRole.PE_TEACHER, Reaction.STARTLED, "うおっ！？", "ホイッスルが飛んだ！");
		s(NpcRole.PE_TEACHER, Reaction.LAUGH, "はっはっは！元気だな！");

		s(NpcRole.STATION_STAFF, Reaction.STARTLED, "ホームで何事だ！", "うわっ、電車が来るのに！");
		s(NpcRole.STATION_STAFF, Reaction.ANGRY, "危険です！黄色い線の内側へ！", "駅構内での迷惑行為はおやめください！", "改札を通してください！");
		s(NpcRole.STATION_STAFF, Reaction.CHASE, "お客様ー！止まってくださーい！", "電車に乗らないでー！");
		s(NpcRole.STATION_STAFF, Reaction.CALL_SECURITY, "駅事務室です！応援を！", "駅構内で迷惑客です！");
		s(NpcRole.STATION_STAFF, Reaction.LAUGH, "ぷっ…発車ベルが鳴ってるのにwww");

		s(NpcRole.ARCADE_STAFF, Reaction.STARTLED, "筐体がー！", "ひっ、景品が！");
		s(NpcRole.ARCADE_STAFF, Reaction.ANGRY, "筐体を揺らさないで！", "台を叩かないでください！", "メダルを拾ってー！");
		s(NpcRole.ARCADE_STAFF, Reaction.CHASE, "台を壊さないでー！", "待てー！弁償してもらうぞ！");
		s(NpcRole.ARCADE_STAFF, Reaction.CALL_SECURITY, "ゲーセンです！暴れてる人が！", "監視カメラに映ってます！警備室！");
		s(NpcRole.ARCADE_STAFF, Reaction.LAUGH, "新記録ww やるなぁwww");

		s(NpcRole.THEATER_STAFF, Reaction.STARTLED, "上映中ですよ…ひっ！", "うわっ、スクリーンが！");
		s(NpcRole.THEATER_STAFF, Reaction.ANGRY, "上映中はお静かに！", "他のお客様の迷惑です！", "鑑賞のマナーを守ってください！");
		s(NpcRole.THEATER_STAFF, Reaction.CHASE, "お客様ー！退場してくださーい！", "ポップコーンを置いてってー！");
		s(NpcRole.THEATER_STAFF, Reaction.CALL_SECURITY, "シアターです！迷惑客が！", "上映を止めるわけには…警備室！");
		s(NpcRole.THEATER_STAFF, Reaction.LAUGH, "ふふっ…今のは笑えるww");

		s(NpcRole.PARK_VISITOR, Reaction.LAUGH, "噴水ー！？www", "すごい水柱www", "何あれwww 撮ろうwww", "ベンチから見ててよかったwww");
		s(NpcRole.PARK_VISITOR, Reaction.STARTLED, "わっ！水が！", "びしょ濡れになる！");
		s(NpcRole.PARK_VISITOR, Reaction.FLEE, "ひゃー！濡れるー！", "噴水が爆発したー！");
		s(NpcRole.PARK_VISITOR, Reaction.ANGRY, "公園で何してるの！", "散歩の邪魔です！");
		s(NpcRole.PARK_VISITOR, Reaction.EMBARRASSED, "み、見られてた…？");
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
	/** 警備員への差し入れ（買収）。 */
	public static final String[] BRIBE_OK = {"…今回だけだぞ", "…見なかったことにする", "ありがとう。今回は目をつぶろう", "うまい…今日は勤務外だ", "…ほら、行け。今回だけだ"};
	public static final String[] BRIBE_NO = {"勤務中だ", "そんなものでは動かん", "気持ちだけもらっておく"};
	public static final String ESCORT_AFTER = "二度と来るなよ！";

	// ---------------------------------------------------------------- 人助け・好感度

	/** 良いこと（ゴミ拾い・人助け・片付け）を見た周りの NPC の好意的なセリフ。 */
	public static final String[] PRAISE = {"えらい！", "助かります！", "いい人だなぁ…", "ありがとう！", "素敵！", "立派ねぇ", "見直した！", "なんて親切な…"};

	private static final String[] THANKS_GENERIC = {"ありがとうございます！", "助かりました！", "本当に助かった…！", "あなたは命の恩人です！", "感動しました…！", "なんて優しいんだ！"};
	private static final Map<NpcRole, String[]> THANKS_SPECIFIC = new EnumMap<>(NpcRole.class);
	static {
		THANKS_SPECIFIC.put(NpcRole.SHOPPER, new String[] {"お買い物、続けられます！"});
		THANKS_SPECIFIC.put(NpcRole.PEDESTRIAN, new String[] {"いい街ですね、ここは"});
		THANKS_SPECIFIC.put(NpcRole.CLERK, new String[] {"お客様…ありがとうございます！", "今度サービスしますね！"});
		THANKS_SPECIFIC.put(NpcRole.OFFICE_WORKER, new String[] {"これで定時で帰れます！"});
		THANKS_SPECIFIC.put(NpcRole.BOSS, new String[] {"君、見どころがあるな！"});
		THANKS_SPECIFIC.put(NpcRole.TEACHER, new String[] {"先生、感動しました！"});
		THANKS_SPECIFIC.put(NpcRole.PRINCIPAL, new String[] {"君は表彰ものですぞ！"});
		THANKS_SPECIFIC.put(NpcRole.STUDENT, new String[] {"マジ神！ありがと！"});
		THANKS_SPECIFIC.put(NpcRole.LIBRARIAN, new String[] {"本当に助かりました。静かに感謝を…"});
		THANKS_SPECIFIC.put(NpcRole.PARK_VISITOR, new String[] {"今日はいい散歩日和だ！"});
		THANKS_SPECIFIC.put(NpcRole.WAITER, new String[] {"ドリンク1杯サービスします！"});
	}

	/** お礼のセリフ（役ごと。共通＋役専用で必ず5個以上）。 */
	public static List<String> thanksPool(NpcRole role) {
		Set<String> set = new LinkedHashSet<>();
		String[] sp = THANKS_SPECIFIC.get(role);
		if (sp != null) for (String l : sp) set.add(l);
		for (String l : THANKS_GENERIC) set.add(l);
		return new ArrayList<>(set);
	}

	public static String thanks(NpcRole role, Random rnd) {
		List<String> p = thanksPool(role);
		return p.get(rnd.nextInt(p.size()));
	}

	/** お願いの頼みセリフ（種類ごとに5個以上）。 */
	public static final String[] ASK_LOST = {"財布を落としたみたい…探してくれませんか？", "大事な鍵をなくしました…近くにあるはず！", "スマホがない…！探してもらえませんか？", "落とし物をしてしまって…お願いします！", "このへんで何か落としたんです…助けて！"};
	public static final String[] ASK_DELIVER = {"この荷物、届けてもらえませんか？", "お届け物をお願いしたいんです！", "手が離せなくて…この荷物を運んで！", "急ぎの荷物なんです、お願いします！", "ちょっと頼まれてくれませんか？荷物です！"};
	public static final String[] ASK_GUIDE = {"道に迷っちゃって…案内してくれませんか？", "目的地まで一緒に来てもらえませんか？", "初めての街で迷子です…助けて！", "あそこまで道案内をお願いします！", "ついて行っていいですか？道が分からなくて…"};
	public static final String[] REMIND = {"お願い、よろしくね！", "待ってますよ！", "頼りにしてます！", "どうなりましたか？", "あと少し、お願いします！"};
	public static final String[] REQUEST_FAIL = {"あ、もういいです…", "…また今度にします", "誰か他の人に頼みます…", "残念…でも大丈夫です", "もう大丈夫です、ありがとう…"};

	private NpcLines() {}
}
