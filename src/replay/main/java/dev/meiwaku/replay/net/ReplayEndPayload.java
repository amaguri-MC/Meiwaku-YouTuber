package dev.meiwaku.replay.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: サーバー側から視聴を打ち切る（stop・死亡・サーバー都合）。ID meiwaku:replay_end。 */
public record ReplayEndPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ReplayEndPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("replay_end"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReplayEndPayload> CODEC = StreamCodec.unit(new ReplayEndPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
