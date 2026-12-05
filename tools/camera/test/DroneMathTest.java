import dev.meiwaku.camera.drone.DroneMath;

/** javac 単体テスト。実行: tools/camera/test/run.sh */
public class DroneMathTest {
	static int fails;

	static void check(boolean ok, String what) { if (!ok) { fails++; System.out.println("NG: " + what); } }

	static boolean near(double a, double b) { return Math.abs(a - b) < 1.0E-9; }

	public static void main(String[] args) {
		// yaw=0 は +Z。前進で +Z、右（strafe+）で -X
		double[] t = DroneMath.target(1, 0, 0, 0);
		check(near(t[0], 0) && near(t[2], DroneMath.MAX_SPEED) && near(t[1], 0), "forward yaw0");
		t = DroneMath.target(0, 1, 0, 0);
		check(near(t[0], -DroneMath.MAX_SPEED) && near(t[2], 0), "right yaw0");
		// yaw=90 は -X。前進で -X、右で -Z... 右手は北(-Z)
		t = DroneMath.target(1, 0, 0, 90);
		check(near(t[0], -DroneMath.MAX_SPEED) && Math.abs(t[2]) < 1.0E-9, "forward yaw90");
		t = DroneMath.target(0, 1, 0, 90);
		check(Math.abs(t[0]) < 1.0E-9 && near(t[2], -DroneMath.MAX_SPEED), "right yaw90");
		// 斜めでも水平速度は最高速度まで
		t = DroneMath.target(1, 1, 0, 33);
		check(near(Math.hypot(t[0], t[2]), DroneMath.MAX_SPEED), "diagonal not faster");
		// 上下
		t = DroneMath.target(0, 0, 1, 0);
		check(near(t[1], DroneMath.VERTICAL_SPEED), "up");
		t = DroneMath.target(0, 0, -5, 0);
		check(near(t[1], -DroneMath.VERTICAL_SPEED), "down clamped");
		// なめらかに目標へ（収束する）
		double[] v = {0, 0, 0};
		double[] goal = DroneMath.target(1, 0, 0, 0);
		for (int i = 0; i < 60; i++) v = DroneMath.smooth(v, goal);
		check(Math.abs(v[2] - goal[2]) < 1.0E-3, "converges");
		v = DroneMath.smooth(new double[] {0, 0, 0}, goal);
		check(v[2] > 0 && v[2] < goal[2], "smooth step");
		// 墜落の判定
		check(DroneMath.crashes(0.4, true), "fast hit crashes");
		check(!DroneMath.crashes(0.2, true), "slow hit safe");
		check(!DroneMath.crashes(0.9, false), "no hit safe");
		check(DroneMath.crashes(DroneMath.CRASH_SPEED, true), "threshold crashes");
		// 高さ上限
		check(near(DroneMath.clampHeight(100, 64), 94), "height cap");
		check(near(DroneMath.clampHeight(70, 64), 70), "below cap");
		// 距離上限
		double[] p = DroneMath.clampRange(0, 0, 0, 10, 0, 0);
		check(near(p[0], 10), "inside range");
		p = DroneMath.clampRange(0, 0, 0, 96, 0, 0);
		check(near(p[0], 48), "range clamp x");
		p = DroneMath.clampRange(10, 20, 30, 10 + 30, 20 + 40, 30 + 60);
		check(near(Math.sqrt(Math.pow(p[0] - 10, 2) + Math.pow(p[1] - 20, 2) + Math.pow(p[2] - 30, 2)), 48), "range clamp 3d");
		// 電池
		check(DroneMath.BATTERY_TICKS == 1800, "battery 90s");
		check(near(DroneMath.batteryFraction(900), 0.5), "battery half");
		check(near(DroneMath.batteryFraction(-3), 0) && near(DroneMath.batteryFraction(99999), 1), "battery clamp");
		if (fails == 0) System.out.println("OK: DroneMathTest all passed");
		else { System.out.println("FAILED: " + fails); System.exit(1); }
	}
}
