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
		// yaw=0 は +Z を向く。自撮りカメラは本人の +Z 側 1.4 に立ち、-Z（yaw=180）を向く
		SelfieMath.Pose p = SelfieMath.selfie(10, 65, 20, 0, SelfieMath.DISTANCE);
		check(near(p.x(), 10) && near(p.y(), 65) && near(p.z(), 21.4), "yaw0 position " + p);
		check(near(Math.abs(p.yaw()), 180) && near(p.pitch(), 0), "yaw0 facing " + p);
		// yaw=90 は -X を向く
		p = SelfieMath.selfie(0, 0, 0, 90, 1.4);
		check(near(p.x(), -1.4) && near(p.z(), 0, 1.0E-9), "yaw90 position " + p);
		check(near(p.yaw(), -90), "yaw90 facing " + p);
		// カメラは本人の目の方を向く: カメラの視線方向の先に目がある
		for (float yaw = -170; yaw <= 170; yaw += 34) {
			SelfieMath.Pose q = SelfieMath.selfie(3, 70, -4, yaw, 1.4);
			double[] f = SelfieMath.lookDir(q.yaw(), q.pitch());
			check(near(q.x() + f[0] * 1.4, 3) && near(q.z() + f[2] * 1.4, -4) && near(q.y(), 70), "faces eye yaw=" + yaw);
			check(SelfieMath.inView(q.x(), q.y(), q.z(), q.yaw(), q.pitch(), SelfieMath.FOV, 3, 70, -4), "eye in view yaw=" + yaw);
		}
		// 壁: 当たらなければ 1.4、近い壁は縮む、極端に近くても最小距離
		check(near(SelfieMath.clipDistance(Double.NaN), 1.4), "no hit NaN");
		check(near(SelfieMath.clipDistance(-1), 1.4), "no hit negative");
		check(near(SelfieMath.clipDistance(5), 1.4), "far wall");
		check(near(SelfieMath.clipDistance(1.0), 0.75), "near wall");
		check(near(SelfieMath.clipDistance(0.1), SelfieMath.MIN_DISTANCE), "very near wall");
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
