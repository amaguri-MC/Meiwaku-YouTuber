package dev.meiwaku.replay.net;

import dev.meiwaku.core.Meiwaku;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: 視聴開始。ID meiwaku:replay_start。直後に {@link ReplayChunkPayload} が clipBytes の合計バイト数だけ続く。
 * commentTicks / commentTexts / commentColors は同じ長さ（流れるコメント。tick は動画の通し時刻）。
 */
public record ReplayStartPayload(String title, long views, List<Integer> clipBytes,
		List<Integer> commentTicks, List<String> commentTexts, List<Integer> commentColors) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ReplayStartPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("replay_start"));

	private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());
	private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> RAW_INTS = ByteBufCodecs.INT.apply(ByteBufCodecs.list());
	private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

	public static final StreamCodec<RegistryFriendlyByteBuf, ReplayStartPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, ReplayStartPayload::title,
		ByteBufCodecs.LONG, ReplayStartPayload::views,
		INTS, ReplayStartPayload::clipBytes,
		INTS, ReplayStartPayload::commentTicks,
		STRINGS, ReplayStartPayload::commentTexts,
		RAW_INTS, ReplayStartPayload::commentColors,
		ReplayStartPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
