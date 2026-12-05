package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S: 録画中、クライアントが実際に画面に映しているカメラ（毎 tick）。ID meiwaku:camera_view。
 * perspective: 0=一人称 1=三人称（後ろ） 2=三人称（前向き＝自分の顔側から見ている＝自撮り）。
 */
public record ViewPayload(double x, double y, double z, float yaw, float pitch, float fov, int perspective) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ViewPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_view"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ViewPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.DOUBLE, ViewPayload::x,
		ByteBufCodecs.DOUBLE, ViewPayload::y,
		ByteBufCodecs.DOUBLE, ViewPayload::z,
		ByteBufCodecs.FLOAT, ViewPayload::yaw,
		ByteBufCodecs.FLOAT, ViewPayload::pitch,
		ByteBufCodecs.FLOAT, ViewPayload::fov,
		ByteBufCodecs.VAR_INT, ViewPayload::perspective,
		ViewPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
