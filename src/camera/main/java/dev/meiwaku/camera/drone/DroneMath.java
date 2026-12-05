package dev.meiwaku.camera.drone;

/** ドローンの動き・制限の計算（MC 非依存の純 Java）。単位は ブロック と tick。 */
public final class DroneMath {
	/** 電池（tick）。90秒。 */
	public static final int BATTERY_TICKS = 90 * 20;
	/** 水平の最高速度（0.5 = 10ブロック/秒）。 */
	public static final double MAX_SPEED = 0.5;
	/** 上下の最高速度。 */
	public static final double VERTICAL_SPEED = 0.3;
	/** 速度が目標に近づく割合（1 tick あたり）。 */
	public static final double RESPONSE = 0.18;
	/** この速さ以上で壁・実体にぶつかると墜落。 */
	public static final double CRASH_SPEED = 0.3;
	/** 操縦者の足元からの最大高さ。 */
	public static final double MAX_HEIGHT = 30.0;
	/** 操縦者からの最大距離。 */
	public static final double MAX_RANGE = 48.0;
	/** 「上空」とみなす地面からの高さ。 */
	public static final double SHOT_HEIGHT = 8.0;
	/** 空撮の撮れ高を記録する間隔（5秒）。 */
	public static final int SHOT_INTERVAL = 100;

	/**
	 * 入力から目標速度 (x,y,z) を作る。fwd/strafe/up は -1〜1（strafe は右が正）。yaw は Minecraft の向き。
	 * 水平は斜めでも速くならないよう長さ1に収める。
	 */
	public static double[] target(float fwd, float strafe, float up, float yaw) {
		double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
		double rx = -Math.cos(Math.toRadians(yaw)), rz = -Math.sin(Math.toRadians(yaw));
		double x = fx * fwd + rx * strafe, z = fz * fwd + rz * strafe;
		double len = Math.sqrt(x * x + z * z);
		if (len > 1.0) { x /= len; z /= len; }
		return new double[] { x * MAX_SPEED, Math.max(-1, Math.min(1, up)) * VERTICAL_SPEED, z * MAX_SPEED };
	}

	/** 現在の速度を目標へ近づける。 */
	public static double[] smooth(double[] vel, double[] target) {
		return new double[] {
			vel[0] + (target[0] - vel[0]) * RESPONSE,
			vel[1] + (target[1] - vel[1]) * RESPONSE,
			vel[2] + (target[2] - vel[2]) * RESPONSE };
	}

	public static double speed(double[] v) { return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); }

	/** ぶつかった（移動が止められた）うえで十分速ければ墜落。 */
	public static boolean crashes(double speedBeforeHit, boolean collided) {
		return collided && speedBeforeHit >= CRASH_SPEED;
	}

	/** 高さの上限（操縦者の足元の Y + MAX_HEIGHT）。 */
	public static double clampHeight(double y, double pilotY) {
		return Math.min(y, pilotY + MAX_HEIGHT);
	}

	/** 操縦者から MAX_RANGE を超えたら、その球面まで引き戻した位置を返す。 */
	public static double[] clampRange(double px, double py, double pz, double x, double y, double z) {
		double dx = x - px, dy = y - py, dz = z - pz;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d <= MAX_RANGE) return new double[] { x, y, z };
		double k = MAX_RANGE / d;
		return new double[] { px + dx * k, py + dy * k, pz + dz * k };
	}

	/** 電池の残り割合 0〜1。 */
	public static float batteryFraction(int battery) { return Math.max(0, Math.min(BATTERY_TICKS, battery)) / (float) BATTERY_TICKS; }

	private DroneMath() {}
}
