package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 録画の状態（HUD 用）。ID meiwaku:camera_state。elapsed=経過tick、remaining=SDの残りtick（開始時点の残り−経過）。 */
public record RecStatePayload(boolean recording, int elapsed, int remaining, int capacity) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RecStatePayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RecStatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, RecStatePayload::recording,
		ByteBufCodecs.VAR_INT, RecStatePayload::elapsed,
		ByteBufCodecs.VAR_INT, RecStatePayload::remaining,
		ByteBufCodecs.VAR_INT, RecStatePayload::capacity,
		RecStatePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
