package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: ドローン操縦の入力（毎 tick）。fwd/strafe/up は -1,0,1。yaw/pitch は操縦者の視線。exit=true で操縦を終える。ID meiwaku:camera_drone_input */
public record DroneInputPayload(int fwd, int strafe, int up, float yaw, float pitch, boolean exit) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DroneInputPayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_drone_input"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DroneInputPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, DroneInputPayload::fwd,
		ByteBufCodecs.VAR_INT, DroneInputPayload::strafe,
		ByteBufCodecs.VAR_INT, DroneInputPayload::up,
		ByteBufCodecs.FLOAT, DroneInputPayload::yaw,
		ByteBufCodecs.FLOAT, DroneInputPayload::pitch,
		ByteBufCodecs.BOOL, DroneInputPayload::exit,
		DroneInputPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
