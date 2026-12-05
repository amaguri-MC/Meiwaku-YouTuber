package dev.meiwaku.replay.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S: 再生位置の報告（数 tick ごと）。ID meiwaku:replay_sync。
 * サーバーはこれでカメラ位置への追従テレポートと声の送出時刻を決める。
 * clip = 再生中のクリップ番号、tick = クリップ内の時刻、state = {@link #LOADING} / {@link #PLAYING} / {@link #PAUSED}、speed = 1 か 2。
 */
public record ReplaySyncPayload(int clip, int tick, int state, int speed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ReplaySyncPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("replay_sync"));
	public static final int LOADING = 0, PLAYING = 1, PAUSED = 2;

	public static final StreamCodec<RegistryFriendlyByteBuf, ReplaySyncPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ReplaySyncPayload::clip,
		ByteBufCodecs.VAR_INT, ReplaySyncPayload::tick,
		ByteBufCodecs.VAR_INT, ReplaySyncPayload::state,
		ByteBufCodecs.VAR_INT, ReplaySyncPayload::speed,
		ReplaySyncPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
