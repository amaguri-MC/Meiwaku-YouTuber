package dev.meiwaku.core.voice;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import dev.meiwaku.core.Meiwaku;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** fabric.mod.json の "voicechat" entrypoint。SVC があるときだけ読み込まれる。 */
public final class MeiwakuVoicePlugin implements VoicechatPlugin {
	private static volatile VoicechatServerApi server;

	@Override
	public String getPluginId() { return Meiwaku.MODID; }

	@Override
	public void registerEvents(EventRegistration reg) {
		reg.registerEvent(VoicechatServerStartedEvent.class, e -> { server = e.getVoicechat(); VoiceHub.ready = true; });
		reg.registerEvent(VoicechatServerStoppedEvent.class, e -> { server = null; VoiceHub.ready = false; });
		reg.registerEvent(MicrophonePacketEvent.class, e -> {
			VoicechatConnection c = e.getSenderConnection();
			if (c == null || c.getPlayer() == null) return;
			UUID speaker = c.getPlayer().getUuid();
			byte[] data = e.getPacket().getOpusEncodedData();
			if (data == null || data.length == 0) return;
			boolean wh = e.getPacket().isWhispering();
			for (VoiceHub.MicListener l : VoiceHub.MIC) {
				try { l.onMic(speaker, data, wh); } catch (RuntimeException ex) { Meiwaku.LOG.error("mic listener", ex); }
			}
		});
	}

	@SuppressWarnings("deprecation")
	static VoiceHub.Playback openPlayback(ServerPlayer listener) {
		VoicechatServerApi api = server;
		if (api == null) return null;
		VoicechatConnection conn = api.getConnectionOf(listener.getUUID());
		if (conn == null || !conn.isInstalled()) return null;
		StaticAudioChannel ch = api.createStaticAudioChannel(UUID.randomUUID(), api.fromServerLevel(listener.level()), conn);
		if (ch == null) return null;
		return new VoiceHub.Playback() {
			@Override public void send(byte[] opus) { ch.send(opus); }
			@Override public void close() { ch.flush(); }
		};
	}
}
