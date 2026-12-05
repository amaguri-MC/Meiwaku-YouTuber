package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: 自撮りの入／切。ID meiwaku:camera_selfie */
public record SelfiePayload(boolean on) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SelfiePayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_selfie"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelfiePayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.BOOL, SelfiePayload::on, SelfiePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
