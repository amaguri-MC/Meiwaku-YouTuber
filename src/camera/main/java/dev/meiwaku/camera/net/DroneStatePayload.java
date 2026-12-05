package dev.meiwaku.camera.net;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 操縦の状態。piloting=false で操縦終了。battery=電池の残り tick、height=操縦者の足元からの高さ、distance=操縦者からの距離（ブロック）。ID meiwaku:camera_drone_state */
public record DroneStatePayload(boolean piloting, int entityId, int battery, int height, int distance) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DroneStatePayload> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("camera_drone_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DroneStatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, DroneStatePayload::piloting,
		ByteBufCodecs.VAR_INT, DroneStatePayload::entityId,
		ByteBufCodecs.VAR_INT, DroneStatePayload::battery,
		ByteBufCodecs.VAR_INT, DroneStatePayload::height,
		ByteBufCodecs.VAR_INT, DroneStatePayload::distance,
		DroneStatePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
