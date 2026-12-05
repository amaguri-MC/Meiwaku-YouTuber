package dev.meiwaku.channel.logic;

import dev.meiwaku.core.prank.PrankType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 撮れ高から釣りタイトルを作る（MC非依存）。variant を変えると別案が出る。 */
public final class TitleGenerator {
	private static final Map<PrankType, String> PHRASE = new EnumMap<>(PrankType.class);

	static {
		PHRASE.put(PrankType.COLA_GEYSER, "メントスコーラ大噴射");
		PHRASE.put(PrankType.COLA_ROCKET, "メントスコーラで人間ロケット");
		PHRASE.put(PrankType.WHOOPEE_SIT, "ブーブークッションドッキリ");
		PHRASE.put(PrankType.CART_RIDE, "店内でカート爆走");
		PHRASE.put(PrankType.CART_CRASH, "カート全力激突");
		PHRASE.put(PrankType.SHELF_COLLAPSE, "商品棚ドミノ倒し");
		PHRASE.put(PrankType.PRODUCT_SCATTER, "商品ぶちまけ");
		PHRASE.put(PrankType.SLIP, "バナナの皮で大転倒");
		PHRASE.put(PrankType.AIRHORN, "エアホーン大音量ドッキリ");
		PHRASE.put(PrankType.CONFETTI, "クラッカー乱射");
		PHRASE.put(PrankType.PAINT_SPLAT, "ペンキ風船ドッキリ");
		PHRASE.put(PrankType.FAKE_SPIDER, "おもちゃのクモドッキリ");
		PHRASE.put(PrankType.MEGAPHONE, "拡声器で絶叫");
		PHRASE.put(PrankType.EXTINGUISHER_JET, "消火器ジェット噴射");
		PHRASE.put(PrankType.FURNITURE_JUMP, "家具屋のベッドでジャンプ");
		PHRASE.put(PrankType.FURNITURE_BREAK, "売り物を全力で破壊");
		PHRASE.put(PrankType.OFFICE_CHAOS, "オフィス大暴れ");
		PHRASE.put(PrankType.NPC_STARTLED, "全員びっくり");
		PHRASE.put(PrankType.NPC_EMBARRASSED, "赤面ドッキリ");
		PHRASE.put(PrankType.NPC_LAUGH, "大爆笑");
		PHRASE.put(PrankType.NPC_ANGRY, "ブチギレ案件");
		PHRASE.put(PrankType.NPC_CHASE, "店員さんとガチ鬼ごっこ");
		PHRASE.put(PrankType.NPC_FALL, "全員すっ転ぶ");
		PHRASE.put(PrankType.TEACHER_SCOLD, "職員室で説教");
		PHRASE.put(PrankType.SECURITY_CAUGHT, "警備員に捕まる");
		PHRASE.put(PrankType.CAR_HONK, "車道でクラクション");
		PHRASE.put(PrankType.CAR_HIT, "車にはねられる");
		PHRASE.put(PrankType.SELFIE_TALK, "ぶっちゃけトーク");
		PHRASE.put(PrankType.PLAYER_HURT, "体を張った結果");
		PHRASE.put(PrankType.PLAYER_DEATH, "撮影者が死亡");
		PHRASE.put(PrankType.BROADCAST_JACK, "館内放送ジャック");
		PHRASE.put(PrankType.DISGUISE, "店員になりすまし");
		PHRASE.put(PrankType.DISGUISE_BUSTED, "なりすましがバレる瞬間");
		PHRASE.put(PrankType.ELEVATOR_ALL_FLOORS, "エレベーター全階押し");
		PHRASE.put(PrankType.CHAIR_RACE, "オフィスチェア耐久レース");
		PHRASE.put(PrankType.CHAIR_SPIN, "椅子で高速回転");
		PHRASE.put(PrankType.CARDBOARD_SNEAK, "段ボールで潜入");
		PHRASE.put(PrankType.CARDBOARD_FOUND, "段ボールがバレる瞬間");
		PHRASE.put(PrankType.ALARM_CLOCK, "爆音目覚まし");
		PHRASE.put(PrankType.SLIME_SLIP, "スライム床で全員すべる");
		PHRASE.put(PrankType.SMOKE_PANIC, "煙玉で大パニック");
		PHRASE.put(PrankType.DRONE_SHOT, "ドローン空撮");
		PHRASE.put(PrankType.TRASH_PICKUP, "ゴミ拾い");
		PHRASE.put(PrankType.HELP_NPC, "人助け");
		PHRASE.put(PrankType.CLEANUP, "後片付け");
		PHRASE.put(PrankType.DRONE_CRASH, "ドローン墜落");
		PHRASE.put(PrankType.AUTO_DOOR_SPAM, "自動ドア往復ダッシュ");
		PHRASE.put(PrankType.DRINK_BAR_MIX, "ドリンクバー全部混ぜ");
		PHRASE.put(PrankType.CALL_BUTTON_SPAM, "呼び出しボタン連打");
		PHRASE.put(PrankType.LIBRARY_NOISE, "図書館で大騒ぎ");
		PHRASE.put(PrankType.FOUNTAIN_GEYSER, "噴水大噴火");
		PHRASE.put(PrankType.ARCADE_SHAKE, "ゲーセンで筐体揺らし");
		PHRASE.put(PrankType.PUNCH_RECORD, "パンチ力測定");
		PHRASE.put(PrankType.MEDAL_SPILL, "メダルぶちまけ");
		PHRASE.put(PrankType.MOVIE_DISTURB, "映画館で大暴れ");
		PHRASE.put(PrankType.GYM_STUNT, "体育館で大技");
		PHRASE.put(PrankType.TRAIN_RIDE, "電車を乗り回し");
		PHRASE.put(PrankType.TICKET_GATE_JAM, "改札で大渋滞");
	}

	/** 良いことをした動画（好感度回復）の釣りタイトル。 */
	private static final String[] GOOD = {
		"【改心】迷惑系YouTuberが%sしてみた", "【感動】迷惑系が本気で%sした結果", "【好感度回復】%sしたら評価が変わった",
		"【密着】迷惑系YouTuberの%s", "【見直した】まさかの%sで反響", "【ガチ】炎上後に%sしてみた",
	};

	private static final String[] ONE = {
		"【検証】%sやってみた結果www",
		"【閲覧注意】%sしたらとんでもないことにwww",
		"【神回】%s【ドッキリ】",
		"【炎上覚悟】%sやってみた",
		"【衝撃】%sの一部始終",
		"【放送事故】%sで大変なことにwww",
		"%sやってみたら予想外すぎた【マイクラ】",
		"【ガチ】%sを本気でやってみた"};
	private static final String[] TWO = {
		"【検証】%sと%sを同時にやってみた結果www",
		"%sからの%sで大惨事www",
		"【神回】%s→%s【一部始終】",
		"【炎上覚悟】%s＆%sやってみた",
		"%s、そして%s…どうしてこうなった"};
	private static final String[] NONE = {
		"【検証】何も起きなかった日の記録",
		"【日常】ただ歩くだけの動画",
		"【雑談】とくに何もしない動画",
		"【虚無】撮れ高ゼロでお送りします"};
	private static final String[] TALK = {
		"【雑談】撮れ高ゼロで語るだけの動画",
		"【ぶっちゃけ】最近のこと話します",
		"【トーク】何も起きないので喋ります"};

	public static String phrase(PrankType t) {
		String s = PHRASE.get(t);
		return s != null ? s : t.label;
	}

	/** 通し時間軸のタグから、価値の高い順に種類を並べる（映っているもの優先）。 */
	static List<PrankType> topTypes(List<VideoScoring.Tag> tags) {
		Map<PrankType, Double> w = new EnumMap<>(PrankType.class);
		for (VideoScoring.Tag t : tags) {
			if (t.type() == PrankType.SELFIE_TALK) continue;
			w.merge(t.type(), t.type().score * t.intensity() * (t.onCamera() ? 1.0 : 0.25), Double::sum);
		}
		List<Map.Entry<PrankType, Double>> es = new ArrayList<>(w.entrySet());
		es.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
		List<PrankType> out = new ArrayList<>();
		for (Map.Entry<PrankType, Double> e : es) out.add(e.getKey());
		return out;
	}

	/**
	 * @param talkHeavy 撮れ高が無くトークが多い動画か
	 * @param variant   別案を出すための番号（0 から）
	 */
	public static String generate(List<VideoScoring.Tag> tags, boolean talkHeavy, int variant) {
		List<PrankType> top = topTypes(tags);
		int v = Math.floorMod(variant, 1000);
		if (top.isEmpty()) {
			String[] src = talkHeavy ? TALK : NONE;
			return src[v % src.length];
		}
		if (top.get(0).flame < 0) return String.format(GOOD[v % GOOD.length], phrase(top.get(0)));
		if (top.size() == 1 || v % 3 != 2) {
			return String.format(ONE[v % ONE.length], phrase(top.get(0)));
		}
		return String.format(TWO[(v / 3) % TWO.length], phrase(top.get(0)), phrase(top.get(1)));
	}

	private TitleGenerator() {}
}
