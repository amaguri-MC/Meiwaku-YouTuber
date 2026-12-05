package dev.meiwaku.channel.data;

import com.mojang.serialization.Codec;
import dev.meiwaku.core.Meiwaku;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** ワールドに 1 つ。プレイヤーごとのチャンネルを持つ。 */
public final class ChannelData extends SavedData {
	public static final Codec<ChannelData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Channel.CODEC)
		.xmap(m -> new ChannelData(m), d -> d.channels);

	public static final SavedDataType<ChannelData> TYPE = new SavedDataType<>(
		Meiwaku.id("channel"), () -> new ChannelData(), CODEC, DataFixTypes.LEVEL);

	private final Map<UUID, Channel> channels = new HashMap<>();

	public ChannelData() {}

	private ChannelData(Map<UUID, Channel> m) { channels.putAll(m); }

	public static ChannelData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** 無ければ作る。 */
	public Channel channel(UUID id) {
		return channels.computeIfAbsent(id, k -> new Channel());
	}

	public Channel find(UUID id) { return channels.get(id); }

	public Iterable<Map.Entry<UUID, Channel>> all() { return channels.entrySet(); }

	public void reset(UUID id) {
		channels.remove(id);
		setDirty();
	}
}
