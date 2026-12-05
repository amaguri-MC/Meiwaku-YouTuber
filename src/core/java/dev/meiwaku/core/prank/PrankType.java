package dev.meiwaku.core.prank;

/**
 * 撮れ高になる出来事の種類（MC非依存）。録画中のカメラに映ると「タグ」として動画に残り、
 * channel 担当が再生数・コメントに変える。
 * score = 基礎点（1回あたり）。flame = 炎上度（悪質さ。高いほど伸びるが炎上・BANに近づく。マイナスは好感度回復＝炎上度が下がる）。
 * reaction = NPC の反応から出る出来事か（npc 担当はこれに反応し直さない＝無限連鎖防止）。
 */
public enum PrankType {
	// --- 道具（props 担当が出す） ---
	COLA_GEYSER("メントスコーラ噴射", 120, 1, false),
	COLA_ROCKET("メントスコーラで人間ロケット", 220, 2, false),
	WHOOPEE_SIT("ブーブークッション", 150, 1, false),
	CART_RIDE("カートで爆走", 40, 1, false),
	CART_CRASH("カートで激突", 140, 2, false),
	SHELF_COLLAPSE("商品棚が崩壊", 200, 4, false),
	PRODUCT_SCATTER("商品をぶちまけ", 60, 2, false),
	SLIP("バナナで転倒", 110, 1, false),
	AIRHORN("エアホーンで驚かす", 70, 1, false),
	CONFETTI("クラッカー", 40, 0, false),
	PAINT_SPLAT("ペンキ風船", 90, 3, false),
	FAKE_SPIDER("おもちゃのクモ", 80, 1, false),
	MEGAPHONE("拡声器で叫ぶ", 50, 1, false),
	EXTINGUISHER_JET("消火器ジェット", 130, 3, false),
	FURNITURE_JUMP("売り物ベッドでジャンプ", 60, 1, false),
	FURNITURE_BREAK("売り物を壊す", 120, 4, false),
	OFFICE_CHAOS("オフィスで大暴れ", 90, 2, false),
	// --- NPC の反応（npc 担当が出す） ---
	NPC_STARTLED("NPCがびっくり", 50, 0, true),
	NPC_EMBARRASSED("NPCが赤面", 60, 0, true),
	NPC_LAUGH("NPCが大笑い", 50, 0, true),
	NPC_ANGRY("NPCがブチギレ", 90, 1, true),
	NPC_CHASE("店員に追いかけられる", 140, 1, true),
	NPC_FALL("NPCがすっ転ぶ", 100, 1, true),
	TEACHER_SCOLD("先生に説教される", 120, 1, true),
	SECURITY_CAUGHT("警備員に捕まる", 260, 2, true),
	CAR_HONK("車にクラクション", 40, 0, true),
	CAR_HIT("車にはねられる", 180, 2, true),
	// --- 撮影者本人（camera 担当が出す） ---
	SELFIE_TALK("自撮りでトーク", 15, 0, true),
	PLAYER_HURT("撮影者が痛い目に", 60, 0, true),
	PLAYER_DEATH("撮影者が死亡", 250, 1, true),
	// --- 第2弾（extra 担当ほか） ---
	BROADCAST_JACK("館内放送ジャック", 160, 2, false),
	DISGUISE("店員になりすまし", 90, 1, false),
	DISGUISE_BUSTED("なりすましがバレる", 200, 2, true),
	ELEVATOR_ALL_FLOORS("エレベーター全階押し", 130, 2, false),
	CHAIR_RACE("オフィスチェアレース", 80, 1, false),
	CHAIR_SPIN("椅子で高速回転", 40, 0, false),
	CARDBOARD_SNEAK("段ボールで潜入", 70, 0, false),
	CARDBOARD_FOUND("段ボールが見つかる", 150, 1, true),
	ALARM_CLOCK("爆音目覚まし", 100, 1, false),
	SLIME_SLIP("スライム床で全員すべる", 140, 2, false),
	SMOKE_PANIC("煙玉で大パニック", 160, 3, false),
	DRONE_SHOT("ドローン空撮", 30, 0, false),
	DRONE_CRASH("ドローン墜落", 120, 1, false),
	// --- 第2弾の舞台（venue 担当） ---
	AUTO_DOOR_SPAM("自動ドアで遊ぶ", 40, 1, false),
	DRINK_BAR_MIX("ドリンクバー全部混ぜ", 110, 1, false),
	CALL_BUTTON_SPAM("呼び出しボタン連打", 90, 1, false),
	LIBRARY_NOISE("図書館で大騒ぎ", 100, 1, false),
	FOUNTAIN_GEYSER("噴水にメントスコーラ", 230, 2, false),
	ARCADE_SHAKE("UFOキャッチャーを揺らす", 90, 2, false),
	PUNCH_RECORD("パンチングマシンで新記録", 80, 0, false),
	MEDAL_SPILL("メダルをぶちまけ", 120, 2, false),
	MOVIE_DISTURB("上映中に大騒ぎ", 110, 2, false),
	GYM_STUNT("体育館で大技", 90, 0, false),
	TRAIN_RIDE("電車で迷惑行為", 100, 2, false),
	TICKET_GATE_JAM("改札で引っかかる", 70, 0, false),
	// --- 好感度回復（flame がマイナス＝炎上度を下げる。動画に映ってアップされた時だけ効く） ---
	TRASH_PICKUP("ゴミ拾い", 30, -6, false),
	HELP_NPC("人助け", 80, -15, false),
	CLEANUP("散らかした物を片付け", 25, -4, false);

	public final String label;
	public final int score;
	public final int flame;
	public final boolean reaction;

	PrankType(String label, int score, int flame, boolean reaction) {
		this.label = label;
		this.score = score;
		this.flame = flame;
		this.reaction = reaction;
	}

	/** 名前から引く（不明なら null）。録画ファイルには name() で保存する。 */
	public static PrankType byName(String name) {
		try { return valueOf(name); } catch (IllegalArgumentException e) { return null; }
	}
}
