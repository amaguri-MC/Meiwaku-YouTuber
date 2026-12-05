package dev.meiwaku.venue.logic;

/**
 * 電車の運行表（MC非依存・純関数）。時刻 t(tick) → 位置・速度・ドア・停止。
 * 端から来て停止点で止まり、ドアが開き、10秒後に閉まり、走り去る。停止の30秒後にまた来る（来る向きは毎回逆＝往復）。
 * 道のり s は走路（マーカー列）の始点=0、終点=length。両端の外側に ext ブロックの助走路がある。
 */
public final class TrainSchedule {
	public enum Phase { ABSENT, APPROACH, DOORS_OPENING, DWELL, DOORS_CLOSING, DEPART }

	/** @param s 走路上の位置（-ext〜length+ext）@param speed s 方向を正とする速度(blocks/tick) @param door 0=閉〜1=全開 @param dwellTick 停車後の経過tick（停車中以外 -1） */
	public record State(long run, int dir, Phase phase, double s, double speed, double door, boolean visible, int dwellTick) {}

	public static final int DWELL_TICKS = 200;      // 停車（ドアが開いてから閉まりきるまで）10秒
	public static final int DOOR_TICKS = 30;        // ドアの開閉にかかる時間
	public static final int GAP_TICKS = 600;        // 発車から次の到着まで30秒
	public static final int MELODY_AT = 100;        // 停車後この tick で発車メロディ
	public static final int CLOSE_WARN_AT = DWELL_TICKS - DOOR_TICKS;

	private final double length, stopS, ext, v, a;
	private final double uStop[] = new double[2];
	private final double d, dB, tc, tb;
	private final int t1, tdep, period;

	/** @param cruise 巡航速度(blocks/tick) @param accel 加減速(blocks/tick^2) */
	public TrainSchedule(double length, double stopS, double ext, double cruise, double accel) {
		this.length = length; this.stopS = stopS; this.ext = ext; this.v = cruise;
		double dir0 = ext + stopS, dir1 = ext + (length - stopS);
		double minStop = Math.min(dir0, dir1);
		// 止まる距離が足りなければ減速を強める
		double acc = Math.max(accel, cruise * cruise / (2.0 * minStop * 0.9));
		this.a = acc;
		this.uStop[0] = dir0; this.uStop[1] = dir1;
		this.d = length + 2.0 * ext;
		this.dB = v * v / (2.0 * a);
		this.tb = v / a;
		// 到着側の巡航時間は向きで変わるので、短い方に合わせて「最大」を t1 に採る（周期固定のため）
		double tcMax = Math.max(dir0, dir1) - dB;
		this.tc = tcMax / v;
		double tdMax = tb + (d - Math.min(dir0, dir1) - dB) / v;
		this.t1 = (int) Math.ceil(tc + tb);
		this.tdep = (int) Math.ceil(tdMax);
		this.period = DWELL_TICKS + GAP_TICKS;
	}

	public int period() { return period; }
	public double length() { return length; }
	public double stopS() { return stopS; }
	public double ext() { return ext; }

	public State at(long t) {
		long tau = t + t1;
		long k = Math.floorDiv(tau, (long) period);
		int tin = (int) (tau - k * period);
		int dir = Math.floorMod(k, 2L) == 0 ? 1 : -1;
		double us = uStop[dir > 0 ? 0 : 1];
		if (tin < t1) { // 到着: 到着の t1 より前に走り出す（向きで距離が違うので終端から逆算）
			double tcHere = (us - dB) / v;
			double startOffset = t1 - (tcHere + tb);   // この向きで走り出すまでの待ち
			double te = tin - startOffset;
			if (te < 0) return new State(k, dir, Phase.ABSENT, sOf(dir, 0), 0, 0, false, -1);
			double u, sp;
			if (te <= tcHere) { u = v * te; sp = v; }
			else { double q = Math.min(te - tcHere, tb); u = (us - dB) + v * q - a * q * q / 2.0; sp = v - a * q; }
			return new State(k, dir, Phase.APPROACH, sOf(dir, u), sp * dir, 0, true, -1);
		}
		int dw = tin - t1;
		if (dw < DWELL_TICKS) {
			double door;
			Phase ph;
			if (dw < DOOR_TICKS) { door = dw / (double) DOOR_TICKS; ph = Phase.DOORS_OPENING; }
			else if (dw < CLOSE_WARN_AT) { door = 1.0; ph = Phase.DWELL; }
			else { door = (DWELL_TICKS - dw) / (double) DOOR_TICKS; ph = Phase.DOORS_CLOSING; }
			return new State(k, dir, ph, stopS, 0, door, true, dw);
		}
		double te = tin - t1 - DWELL_TICKS;
		double u, sp;
		if (te <= tb) { u = us + a * te * te / 2.0; sp = a * te; }
		else { u = us + dB + v * (te - tb); sp = v; }
		if (u >= d) return new State(k, dir, Phase.ABSENT, sOf(dir, d), 0, 0, false, -1);
		return new State(k, dir, Phase.DEPART, sOf(dir, u), sp * dir, 0, true, -1);
	}

	private double sOf(int dir, double u) { return dir > 0 ? u - ext : length + ext - u; }

	/** 停車（到着の瞬間）の時刻。k 番目の停車の開始 tick。 */
	public long stopTime(long k) { return k * period; }

	public int arrivalTicks() { return t1; }
	public int departTicks() { return tdep; }
}
