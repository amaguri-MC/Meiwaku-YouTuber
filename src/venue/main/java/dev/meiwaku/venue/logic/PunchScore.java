package dev.meiwaku.venue.logic;

/** パンチングマシンの点数（MC非依存）。落下中の攻撃・走り攻撃でボーナス。 */
public final class PunchScore {
	public static final int HOUSE_RECORD = 300;

	/** @param charge 攻撃クールダウンの回復度 0〜1 @param sprinting 走り攻撃 @param fallDistance 落下距離（ブロック） @param weaponDamage 手に持った物の攻撃力 @param roll 0〜99 の乱数 */
	public static int score(double charge, boolean sprinting, double fallDistance, double weaponDamage, int roll) {
		double c = Math.max(0.0, Math.min(1.0, charge));
		double base = 150.0 + 250.0 * c * c;
		if (sprinting) base += 220.0;
		base += Math.min(8.0, Math.max(0.0, fallDistance)) * 90.0;
		base += Math.min(12.0, Math.max(0.0, weaponDamage)) * 35.0;
		return (int) Math.round(base) + Math.max(0, Math.min(99, roll));
	}

	private PunchScore() {}
}
