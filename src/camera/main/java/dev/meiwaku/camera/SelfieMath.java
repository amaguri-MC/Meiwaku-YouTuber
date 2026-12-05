package dev.meiwaku.camera;

/**
 * 録画カメラの視野の計算（MC 非依存の純 Java）。
 * 角度は Minecraft の規約: yaw=0 が +Z（南）、yaw=90 が -X（西）、pitch は下向きが正。
 */
public final class SelfieMath {
	/** 録画のカメラの縦 FOV の既定値（度）。クライアントから届かない tick はこれを使う。 */
	public static final float FOV = 70.0F;
	/** クライアントが送ったカメラ位置を信じる最大距離（プレイヤーの目から）。 */
	public static final double VIEW_TRUST_RANGE = 8.0;

	/** yaw/pitch の視線方向（単位ベクトル）。 */
	public static double[] lookDir(float yaw, float pitch) {
		double cp = Math.cos(Math.toRadians(pitch));
		return new double[] { -Math.sin(Math.toRadians(yaw)) * cp, -Math.sin(Math.toRadians(pitch)), Math.cos(Math.toRadians(yaw)) * cp };
	}

	/** クライアントが送ったカメラ位置を採用してよいか（プレイヤーの目から VIEW_TRUST_RANGE 以内で、数値が有限）。 */
	public static boolean trustView(double eyeX, double eyeY, double eyeZ, double x, double y, double z) {
		if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
		double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
		return dx * dx + dy * dy + dz * dz <= VIEW_TRUST_RANGE * VIEW_TRUST_RANGE;
	}

	/** FOV を 20〜130 度に収める（数値が壊れていたら既定値）。 */
	public static float clampFov(float fov) {
		if (!Float.isFinite(fov)) return FOV;
		return Math.max(20.0F, Math.min(130.0F, fov));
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
