package dev.meiwaku.core.voice;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * Simple Voice Chat との窓口（SVC の型はこのパッケージの中だけで使う。他担当は SVC の型を書かない）。
 * SVC が入っていなければ何もしない（available()==false）。
 * - camera 担当: {@link #onMic} で話者の声（Opus）を受け取り録画に入れる。
 * - replay 担当: {@link #openPlayback} で視聴者だけに声を流す。
 */
public final class VoiceHub {
	/** 声の1フレーム（20ms）を受け取る。呼ばれるのは SVC の音声スレッド（サーバースレッドではない）。 */
	public interface MicListener { void onMic(UUID speaker, byte[] opus, boolean whispering); }

	/** 視聴者だけに聞こえる再生チャンネル。send は 20ms ごとに1フレーム。使い終わったら close。 */
	public interface Playback {
		void send(byte[] opus);
		void close();
	}

	static final List<MicListener> MIC = new CopyOnWriteArrayList<>();
	static volatile boolean ready;

	public static boolean available() {
		return ready && FabricLoader.getInstance().isModLoaded("voicechat");
	}

	public static void onMic(MicListener l) { MIC.add(l); }

	/** listener だけに聞こえるチャンネルを開く。SVC が無い・相手が未接続なら null。 */
	public static Playback openPlayback(ServerPlayer listener) {
		if (!available()) return null;
		return MeiwakuVoicePlugin.openPlayback(listener);
	}

	private VoiceHub() {}
}
