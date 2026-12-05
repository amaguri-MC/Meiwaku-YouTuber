import dev.meiwaku.camera.SelfieMath;
import dev.meiwaku.camera.TimeFmt;

/** javac 単体テスト。実行: tools/camera/test/run.sh */
public class SelfieMathTest {
	static int fails;

	static void check(boolean ok, String what) {
		if (!ok) { fails++; System.out.println("NG: " + what); }
	}

	static boolean near(double a, double b) { return Math.abs(a - b) < 1.0E-6; }

	public static void main(String[] args) {
		// 視線方向: yaw=0 は +Z、yaw=90 は -X、pitch=-90 は真上
		double[] f = SelfieMath.lookDir(0, 0);
		check(near(f[0], 0) && near(f[1], 0) && near(f[2], 1), "look +Z");
		f = SelfieMath.lookDir(90, 0);
		check(near(f[0], -1) && near(f[2], 0, 1.0E-9), "look -X");
		f = SelfieMath.lookDir(0, -90);
		check(near(f[1], 1), "look up");
		// クライアントから届いたカメラ位置の検証（8ブロック以内・有限値のみ）
		check(SelfieMath.trustView(0, 64, 0, 0, 64, 3), "view near");
		check(SelfieMath.trustView(0, 64, 0, 5, 66, 5), "view 7.3");
		check(!SelfieMath.trustView(0, 64, 0, 10, 64, 0), "view far");
		check(!SelfieMath.trustView(0, 64, 0, Double.NaN, 64, 0), "view NaN");
		check(!SelfieMath.trustView(0, 64, 0, 0, Double.POSITIVE_INFINITY, 0), "view inf");
		// FOV
		check(near(SelfieMath.clampFov(70), 70), "fov ok");
		check(near(SelfieMath.clampFov(500), 130) && near(SelfieMath.clampFov(1), 20), "fov clamp");
		check(near(SelfieMath.clampFov(Float.NaN), SelfieMath.FOV), "fov nan");
		// 視野の円錐
		check(SelfieMath.inView(0, 0, 0, 0, 0, 70, 0, 0, 10), "straight ahead");
		check(!SelfieMath.inView(0, 0, 0, 0, 0, 70, 0, 0, -10), "behind");
		check(!SelfieMath.inView(0, 0, 0, 0, 0, 70, 10, 0, 1), "90 deg to the side");
		check(SelfieMath.inView(0, 0, 0, 0, 0, 70, 3, 0, 10), "17 deg side");
		check(SelfieMath.inView(0, 0, 0, 90, 0, 70, -10, 0, 0), "yaw90 looks -X");
		check(SelfieMath.inView(0, 0, 0, 0, -90, 70, 0, 10, 0), "pitch -90 looks up");
		check(SelfieMath.inView(1, 2, 3, 40, 10, 70, 1, 2, 3), "same point");
		// 角度の正規化
		check(near(SelfieMath.wrapDegrees(190), -170), "wrap 190");
		check(near(SelfieMath.wrapDegrees(-190), 170), "wrap -190");
		check(near(SelfieMath.wrapDegrees(540), -180), "wrap 540");
		// 時間表示
		check(TimeFmt.mmss(0).equals("0:00"), "0");
		check(TimeFmt.mmss(20 * 65).equals("1:05"), "1:05");
		check(TimeFmt.mmss(3600).equals("3:00"), "3:00");
		check(TimeFmt.mmss(-5).equals("0:00"), "neg");
		check(TimeFmt.mmss(19).equals("0:00"), "under 1s");
		if (fails == 0) System.out.println("OK: SelfieMathTest all passed");
		else { System.out.println("FAILED: " + fails); System.exit(1); }
	}

	static boolean near(double a, double b, double eps) { return Math.abs(a - b) < eps; }
}
