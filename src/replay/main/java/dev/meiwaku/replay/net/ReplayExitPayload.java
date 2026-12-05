package dev.meiwaku.replay.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: 視聴を終える（最後まで見た・ESC）。ID meiwaku:replay_exit。 */
public record ReplayExitPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ReplayExitPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("replay_exit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReplayExitPayload> CODEC = StreamCodec.unit(new ReplayExitPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
