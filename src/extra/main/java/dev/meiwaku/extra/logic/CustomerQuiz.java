package dev.meiwaku.extra.logic;

import java.util.List;
import java.util.Random;

/** なりすまし店員に買い物客がする質問 10 種（MC 非依存）。選択肢は 3 つで、結果は 感謝／困惑／怒り が 1 つずつ。 */
public final class CustomerQuiz {
	public enum Outcome { THANKS, CONFUSED, ANGRY }

	public record Option(String text, Outcome outcome, String reply) {}

	public record Question(String text, List<Option> options) {}

	private static Question q(String text, String a, String ra, String b, String rb, String c, String rc) {
		return new Question(text, List.of(
			new Option(a, Outcome.THANKS, ra),
			new Option(b, Outcome.CONFUSED, rb),
			new Option(c, Outcome.ANGRY, rc)));
	}

	public static final List<Question> QUESTIONS = List.of(
		q("トイレどこですか？",
			"あちらの突き当たりです", "ありがとう！助かったわ",
			"……トイレは心の中にあります", "えっ？ どういうこと？",
			"自分で探してください", "なによその態度は！"),
		q("このコーラ、賞味期限いつまでですか？",
			"明後日までです。お早めにどうぞ", "ありがとう、じゃあ買うわ",
			"人類が滅びるまでです", "そ、それは安心……？",
			"知りませんよ", "店員のくせに知らないの！？"),
		q("レジはどこですか？",
			"正面のあちらです", "ありがとうございます！",
			"レジは動いています。追いかけてください", "追いかけるの……？",
			"目の前にあるでしょ", "見えてるから聞いてるのよ！"),
		q("安いやつってどれですか？",
			"こちらの特売品がお得です", "あら、本当に安いわ！ありがとう",
			"この店で一番高いのがおすすめです", "え、安いのを聞いたんだけど……",
			"全部高いです", "それが店員の言うこと！？"),
		q("トイレットペーパーはどこですか？",
			"3番通路の奥です。ご案内します", "親切にどうも！",
			"あなたが探しているのは本当に紙ですか？", "哲学的ね……困ったわ",
			"棚にあるでしょ", "どの棚よ！失礼ね！"),
		q("この服、似合いますか？",
			"とてもお似合いです！", "まあ！嬉しいわ",
			"似合うかどうかは宇宙が決めます", "宇宙……？",
			"うーん、微妙です", "ひどい！二度と来ないわ！"),
		q("迷子センターはどこですか？",
			"2階の案内所の隣です", "ありがとう、助かった！",
			"今あなたが迷子です", "私が……迷子……？",
			"自分で連れて行ってください", "冷たい店員ね！"),
		q("試食はありますか？",
			"今日はソーセージの試食があります", "やった！ありがとう",
			"私が試食されたいです", "え、えっと……",
			"ないです", "ケチくさいわね！"),
		q("傘はありますか？",
			"入口の横に置いてあります", "助かるわ！",
			"雨が降るのを待ちましょう", "それは傘じゃないでしょ……",
			"売り物です。買ってください", "貸してくれないの！？"),
		q("駐車場はどっちですか？",
			"出口を出て右手です", "ありがとう、助かりました！",
			"空を飛べば駐車場は要りません", "飛べないんだけど……",
			"知らないです", "それでも店員なの！？"));

	public static Question pick(Random rnd) {
		return QUESTIONS.get(rnd.nextInt(QUESTIONS.size()));
	}

	private CustomerQuiz() {}
}
