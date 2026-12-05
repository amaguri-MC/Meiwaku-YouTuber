package dev.meiwaku.replay.client;

/** 視聴中かどうかなど、Mixin から読む最小限の状態（Mixin は本体クラスを直接触らない）。 */
public final class ReplayClientState {
	/** 視聴中。true の間、本物の実体（id >= 0）は描かない。 */
	public static volatile boolean active;
	/** 視聴中のカメラの FOV（度）。0 以下なら上書きしない。 */
	public static volatile float fov = -1f;

	static void reset() {
		active = false;
		fov = -1f;
	}

	private ReplayClientState() {}
}
