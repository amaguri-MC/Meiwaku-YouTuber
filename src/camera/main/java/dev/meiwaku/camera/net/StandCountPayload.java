package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 自分のカメラスタンドのうち録画中の台数（HUD 用）。ID meiwaku:camera_stand_count */
public record StandCountPayload(int count) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StandCountPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_stand_count"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StandCountPayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, StandCountPayload::count, StandCountPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
