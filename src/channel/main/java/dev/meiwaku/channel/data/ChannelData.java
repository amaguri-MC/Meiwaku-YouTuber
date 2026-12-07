package dev.meiwaku.channel.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import dev.meiwaku.channel.logic.ChannelRoster;
import dev.meiwaku.core.Meiwaku;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * ワールドに 1 つ。メンバーを持つチャンネルの一覧と、誰がどのチャンネルに入っているか（名簿）。
 * 保存形式: {"channels": [Channel...]}。旧形式（プレイヤー UUID → 個人のチャンネル）は、その人 1 人がメンバーのチャンネルとして読む。
 */
public final class ChannelData extends SavedData {
	private static final Codec<ChannelData> CURRENT = Channel.CODEC.listOf().fieldOf("channels").codec()
		.xmap(ChannelData::new, d -> new ArrayList<>(d.channels.values()));

	/** 旧形式。キーはプレイヤー UUID。 */
	private static final Codec<ChannelData> LEGACY = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Channel.CODEC)
		.xmap(ChannelData::fromLegacy, d -> Map.of());

	public static final Codec<ChannelData> CODEC = Codec.either(CURRENT, LEGACY)
		.xmap(e -> e.map(a -> a, b -> b), Either::left);

	public static final SavedDataType<ChannelData> TYPE = new SavedDataType<>(
		Meiwaku.id("channel"), () -> new ChannelData(), CODEC, DataFixTypes.LEVEL);

	/** チャンネル ID → チャンネル。 */
	private final Map<UUID, Channel> channels = new LinkedHashMap<>();
	private ChannelRoster roster = new ChannelRoster();

	public ChannelData() {}

	private ChannelData(Collection<Channel> list) {
		List<ChannelRoster.Group> groups = new ArrayList<>();
		Map<UUID, Channel> byId = new LinkedHashMap<>();
		for (Channel c : list) { groups.add(c.group); byId.put(c.group.id, c); }
		roster = ChannelRoster.fromGroups(groups);
		for (ChannelRoster.Group g : roster.groups()) channels.put(g.id, byId.get(g.id));
	}

	private static ChannelData fromLegacy(Map<UUID, Channel> old) {
		List<Channel> list = new ArrayList<>();
		for (Map.Entry<UUID, Channel> e : old.entrySet()) {
			Channel c = e.getValue();
			c.group = ChannelRoster.legacyGroup(e.getKey(), c.name(), "");
			c.group.markGiven(e.getKey(), c.awards);  // 旧データで既に受け取った再生ボタンは、もう一度渡さない
			list.add(c);
		}
		return new ChannelData(list);
	}

	public static ChannelData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public ChannelRoster roster() { return roster; }

	/** その人のチャンネル。どこにも入っていなければ null。 */
	public Channel of(UUID player) {
		ChannelRoster.Group g = roster.groupOf(player);
		return g == null ? null : channels.get(g.id);
	}

	/** 画面表示用: どこにも入っていなければ空の仮チャンネル（保存されない）。 */
	public Channel ofOrBlank(UUID player) {
		Channel c = of(player);
		return c != null ? c : new Channel();
	}

	/** どこにも入っていなければ、その人だけのチャンネルを作る。 */
	public Channel ensure(UUID player, String playerName) {
		Channel c = of(player);
		if (c != null) return c;
		return createChannel(player, playerName, roster.uniqueName(playerName + "ch")).group() == null ? null : of(player);
	}

	private ChannelRoster.Outcome createChannel(UUID player, String playerName, String name) {
		ChannelRoster.Outcome out = roster.create(player, playerName, name);
		if (out.result() == ChannelRoster.Result.OK) {
			channels.put(out.group().id, new Channel(out.group()));
			setDirty();
		}
		return out;
	}

	public ChannelRoster.Outcome create(UUID player, String playerName, String name) { return createChannel(player, playerName, name); }

	public ChannelRoster.Outcome invite(UUID inviter, UUID invitee) { return roster.invite(inviter, invitee); }

	public ChannelRoster.Outcome join(UUID player, String playerName, String channelName) {
		ChannelRoster.Group g = roster.byName(channelName);
		int awards = g == null || channels.get(g.id) == null ? 0 : channels.get(g.id).awards;
		ChannelRoster.Outcome out = roster.join(player, playerName, channelName, awards);
		if (out.ok()) setDirty();
		return out;
	}

	public ChannelRoster.Outcome leave(UUID player) {
		ChannelRoster.Outcome out = roster.leave(player);
		if (out.result() == ChannelRoster.Result.DISBANDED) channels.remove(out.group().id);
		if (out.ok()) setDirty();
		return out;
	}

	public ChannelRoster.Outcome kick(UUID owner, UUID target) {
		ChannelRoster.Outcome out = roster.kick(owner, target);
		if (out.ok()) setDirty();
		return out;
	}

	public Channel byGroup(ChannelRoster.Group g) { return g == null ? null : channels.get(g.id); }

	public Collection<Channel> all() { return channels.values(); }
}
