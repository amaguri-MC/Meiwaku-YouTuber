package dev.meiwaku.camera.client;

import dev.meiwaku.camera.net.RecStatePayload;

/** サーバーから受けた録画の状態。受信から先は自前の tick で進める（player.tickCount は死亡で戻るので使わない）。 */
public final class RecState {
	private static boolean recording;
	private static int baseElapsed, baseRemaining, capacity = 600;
	private static long receivedAt;
	/** クライアント tick の通算（ポーズ中は進まない）。 */
	private static long clientTicks;

	static void tick() { clientTicks++; }

	static void set(RecStatePayload p) {
		recording = p.recording();
		baseElapsed = p.elapsed();
		baseRemaining = p.remaining();
		capacity = Math.max(1, p.capacity());
		receivedAt = clientTicks;
	}

	private static int stands;

	public static int stands() { return stands; }

	static void setStands(int n) { stands = Math.max(0, n); }

	static void reset() { recording = false; stands = 0; }

	public static boolean recording() { return recording; }
	public static long clientTicks() { return clientTicks; }
	public static int capacity() { return capacity; }

	/** このクリップで撮れる最大の長さ（tick）= 経過 + 残り。 */
	public static int total() { return baseElapsed + baseRemaining; }

	public static int elapsed() { return baseElapsed + (int) (clientTicks - receivedAt); }

	public static int remaining() { return Math.max(0, baseRemaining - (int) (clientTicks - receivedAt)); }

	private RecState() {}
}
