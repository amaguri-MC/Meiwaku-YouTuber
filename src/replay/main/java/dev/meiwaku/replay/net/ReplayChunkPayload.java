package dev.meiwaku.replay.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: クリップ本体（gzip 済みの RecordingIO 形式、声は除く）の一部。ID meiwaku:replay_chunk。
 * 1パケットの上限（約1MB）に収まるよう {@link #MAX_DATA} バイトずつに自前で分割して送る。
 * clip = クリップ番号、offset = そのクリップ内の書き込み位置。
 */
public record ReplayChunkPayload(int clip, int offset, byte[] data) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ReplayChunkPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("replay_chunk"));
	public static final int MAX_DATA = 24_000;

	public static final StreamCodec<RegistryFriendlyByteBuf, ReplayChunkPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ReplayChunkPayload::clip,
		ByteBufCodecs.VAR_INT, ReplayChunkPayload::offset,
		ByteBufCodecs.BYTE_ARRAY, ReplayChunkPayload::data,
		ReplayChunkPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
