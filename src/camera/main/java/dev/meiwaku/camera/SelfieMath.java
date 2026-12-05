package dev.meiwaku.camera;

/**
 * 自撮りカメラと撮影視野の計算（MC 非依存の純 Java）。
 * クライアント（Camera への Mixin）とサーバー（CameraFrame の記録）が同じ式を使うためのクラス。
 * 角度は Minecraft の規約: yaw=0 が +Z（南）、yaw=90 が -X（西）、pitch は下向きが正。
 */
public final class SelfieMath {
	/** 自撮りの腕の長さ（本人の目からカメラまで）。 */
	public static final double DISTANCE = 1.4;
	/** 壁に近づいても残す最小距離。 */
	public static final double MIN_DISTANCE = 0.35;
	/** 壁にめり込まないよう手前で止める余白。 */
	public static final double WALL_MARGIN = 0.25;
	/** 録画のカメラの縦 FOV（度）。 */
	public static final float FOV = 70.0F;

	/** カメラの位置と向き。 */
	public record Pose(double x, double y, double z, float yaw, float pitch) {}

	/** yaw の水平前方向の X 成分。 */
	public static double dirX(float yaw) { return -Math.sin(Math.toRadians(yaw)); }

	/** yaw の水平前方向の Z 成分。 */
	public static double dirZ(float yaw) { return Math.cos(Math.toRadians(yaw)); }

	/** yaw/pitch の視線方向（単位ベクトル）。 */
	public static double[] lookDir(float yaw, float pitch) {
		double cp = Math.cos(Math.toRadians(pitch));
		return new double[] { -Math.sin(Math.toRadians(yaw)) * cp, -Math.sin(Math.toRadians(pitch)), Math.cos(Math.toRadians(yaw)) * cp };
	}

	/** 通常撮影（目の位置と向きそのまま）。 */
	public static Pose normal(double eyeX, double eyeY, double eyeZ, float yaw, float pitch) {
		return new Pose(eyeX, eyeY, eyeZ, yaw, pitch);
	}

	/**
	 * 自撮り: 本人の正面 distance ブロック・目の高さに置き、本人の目の方を向く。
	 * distance は {@link #clipDistance} で壁に合わせて縮めた値を渡す。
	 */
	public static Pose selfie(double eyeX, double eyeY, double eyeZ, float yaw, double distance) {
		double x = eyeX + dirX(yaw) * distance;
		double z = eyeZ + dirZ(yaw) * distance;
		return new Pose(x, eyeY, z, wrapDegrees(yaw + 180.0F), 0.0F);
	}

	/** 自撮りで壁の有無を調べる光線の長さ（本人の目から、余白込み）。 */
	public static double probeLength() { return DISTANCE + WALL_MARGIN; }

	/**
	 * 壁に合わせた距離。hitDistance は目から正面方向の最初の障害物までの距離（当たらなければ負の値か NaN）。
	 * 結果は MIN_DISTANCE 〜 DISTANCE。
	 */
	public static double clipDistance(double hitDistance) {
		if (Double.isNaN(hitDistance) || hitDistance < 0 || hitDistance >= probeLength()) return DISTANCE;
		return Math.max(MIN_DISTANCE, Math.min(DISTANCE, hitDistance - WALL_MARGIN));
	}

	/** 視野の円錐の半角（度）。縦 FOV の半分（35度）と 16:9 の横の半角（約51度）の中間あたりを取る。 */
	public static double coneHalfAngle(float fovDeg) { return fovDeg * 0.65; }

	/** 点 (tx,ty,tz) がカメラの視野の円錐の中にあるか（視線が通るかは呼び出し側で調べる）。 */
	public static boolean inView(double camX, double camY, double camZ, float yaw, float pitch, float fovDeg,
			double tx, double ty, double tz) {
		double dx = tx - camX, dy = ty - camY, dz = tz - camZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1.0E-6) return true;
		double[] f = lookDir(yaw, pitch);
		double dot = (f[0] * dx + f[1] * dy + f[2] * dz) / len;
		dot = Math.max(-1.0, Math.min(1.0, dot));
		return Math.toDegrees(Math.acos(dot)) <= coneHalfAngle(fovDeg);
	}

	/** -180〜180 度にそろえる。 */
	public static float wrapDegrees(float deg) {
		float d = deg % 360.0F;
		if (d >= 180.0F) d -= 360.0F;
		if (d < -180.0F) d += 360.0F;
		return d;
	}

	private SelfieMath() {}
}
