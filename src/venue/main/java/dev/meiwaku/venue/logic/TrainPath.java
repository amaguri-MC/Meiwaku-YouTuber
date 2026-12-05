package dev.meiwaku.venue.logic;

import java.util.ArrayList;
import java.util.List;

/** 電車の走路（マーカー列。MC非依存）。index 順の点列を折れ線として道のり s で引く。両端の外は端の向きに直線で延長する。 */
public final class TrainPath {
	private final double[] x, y, z, cum;
	private final double[] idx;
	private final int n;

	/** @param pts {x,y,z}（ブロック中心座標）を index 昇順に。 @param indices 各点の index 状態（0〜15） */
	public TrainPath(List<double[]> pts, List<Integer> indices) {
		this.n = pts.size();
		if (n < 2) throw new IllegalArgumentException("need 2+ markers");
		x = new double[n]; y = new double[n]; z = new double[n]; cum = new double[n]; idx = new double[n];
		for (int i = 0; i < n; i++) {
			x[i] = pts.get(i)[0]; y[i] = pts.get(i)[1]; z[i] = pts.get(i)[2]; idx[i] = indices.get(i);
			if (i > 0) cum[i] = cum[i - 1] + Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
		}
	}

	public double length() { return cum[n - 1]; }

	/** 停止点: index の真ん中（最小と最大の中間値）に当たる位置の道のり。 */
	public double stopS() {
		double mid = (idx[0] + idx[n - 1]) / 2.0;
		for (int i = 1; i < n; i++) {
			if (mid <= idx[i]) {
				double span = idx[i] - idx[i - 1];
				double f = span <= 0 ? 0 : (mid - idx[i - 1]) / span;
				return cum[i - 1] + f * (cum[i] - cum[i - 1]);
			}
		}
		return cum[n - 1];
	}

	/** 道のり s の位置 {x,y,z}。s<0 / s>length は端の向きに延長。 */
	public double[] at(double s) {
		if (s <= 0) { double[] d = dir(0); return new double[] {x[0] + d[0] * s, y[0], z[0] + d[1] * s}; }
		if (s >= length()) { double[] d = dir(n - 2); double e = s - length(); return new double[] {x[n - 1] + d[0] * e, y[n - 1], z[n - 1] + d[1] * e}; }
		for (int i = 1; i < n; i++) {
			if (s <= cum[i]) {
				double seg = cum[i] - cum[i - 1];
				double f = seg <= 0 ? 0 : (s - cum[i - 1]) / seg;
				return new double[] {x[i - 1] + (x[i] - x[i - 1]) * f, y[i - 1] + (y[i] - y[i - 1]) * f, z[i - 1] + (z[i] - z[i - 1]) * f};
			}
		}
		return new double[] {x[n - 1], y[n - 1], z[n - 1]};
	}

	private double[] dir(int seg) {
		double dx = x[seg + 1] - x[seg], dz = z[seg + 1] - z[seg];
		double l = Math.hypot(dx, dz);
		return l <= 0 ? new double[] {1, 0} : new double[] {dx / l, dz / l};
	}

	/** 始点→終点の主な軸。0 = x 軸沿い、1 = z 軸沿い。 */
	public int axis() { return Math.abs(x[n - 1] - x[0]) >= Math.abs(z[n - 1] - z[0]) ? 0 : 1; }

	/** "x,y,z;x,y,z..." 形式（同期データ用）。indices は "i:" 接頭。 */
	public String encode() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < n; i++) {
			if (i > 0) sb.append(';');
			sb.append((int) idx[i]).append(':').append(x[i]).append(',').append(y[i]).append(',').append(z[i]);
		}
		return sb.toString();
	}

	public static TrainPath decode(String s) {
		if (s == null || s.isEmpty()) return null;
		List<double[]> pts = new ArrayList<>();
		List<Integer> ids = new ArrayList<>();
		try {
			for (String part : s.split(";")) {
				String[] a = part.split(":");
				String[] c = a[1].split(",");
				ids.add(Integer.parseInt(a[0]));
				pts.add(new double[] {Double.parseDouble(c[0]), Double.parseDouble(c[1]), Double.parseDouble(c[2])});
			}
			return pts.size() >= 2 ? new TrainPath(pts, ids) : null;
		} catch (RuntimeException e) {
			return null;
		}
	}
}
