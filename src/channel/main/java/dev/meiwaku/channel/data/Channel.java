package dev.meiwaku.channel.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import dev.meiwaku.channel.logic.ChannelRoster;
import net.minecraft.core.UUIDUtil;

/** プレイヤー 1 人のチャンネル（サーバー保存）。 */
public final class Channel {
	public static final int MAX_VIDEOS = 100;

	private static final Codec<ChannelRoster.Member> MEMBER_CODEC = RecordCodecBuilder.create(i -> i.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(m -> m.id),
		Codec.STRING.optionalFieldOf("name", "").forGetter(m -> m.name)
	).apply(i, ChannelRoster.Member::new));

	public static final Codec<Channel> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.optionalFieldOf("name", "").forGetter(c -> c.group.name),
		Codec.LONG.optionalFieldOf("subs", 0L).forGetter(c -> c.subs),
		Codec.LONG.optionalFieldOf("money", 0L).forGetter(c -> c.money),
		Codec.LONG.optionalFieldOf("total_views", 0L).forGetter(c -> c.totalViews),
		Codec.DOUBLE.optionalFieldOf("flame", 0.0).forGetter(c -> c.flame),
		Codec.LONG.optionalFieldOf("ban_until", 0L).forGetter(c -> c.banUntil),
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("type_uses", Map.of()).forGetter(c -> c.typeUses),
		Video.CODEC.listOf().optionalFieldOf("videos", List.of()).forGetter(c -> c.videos),
		// 旧データ（start 導入前）のチャンネルは開始済みとして読む
		Codec.BOOL.optionalFieldOf("started", true).forGetter(c -> c.started),
		Codec.INT.optionalFieldOf("awards", 0).forGetter(c -> c.awards),
		// --- マルチ対応で追加。旧データには無い（ChannelData が旧形式を読む時に補う） ---
		UUIDUtil.CODEC.optionalFieldOf("id").forGetter(c -> Optional.of(c.group.id)),
		UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(c -> Optional.ofNullable(c.group.owner)),
		MEMBER_CODEC.listOf().optionalFieldOf("members", List.of()).forGetter(c -> c.group.members),
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("given", Map.of()).forGetter(c -> c.group.given)
	).apply(i, Channel::fromSaved));
	public static final int AWARD_SILVER = 1, AWARD_GOLD = 2;

	/** メンバーの名簿（名前・オーナー・メンバー・授与済みの再生ボタン）。 */
	public ChannelRoster.Group group;
	public long subs;
	public long money;
	public long totalViews;
	/** 炎上度 0〜（100 で BAN）。 */
	public double flame;
	/** 使わない（時間で待たされる停止は廃止）。旧データ互換のため残す。 */
	public long banUntil;
	/** 過去の動画で使ったネタの回数（PrankType.name() → 回数）。 */
	public final Map<String, Integer> typeUses;
	/** 古い順。 */
	public final List<Video> videos;
	/** /meiwaku start 済みか（新規チャンネルは false）。 */
	public boolean started;
	/** 授与済みの再生ボタン（AWARD_* のビット）。 */
	public int awards;

	/** 空の（まだ誰のものでもない）チャンネル。画面表示用の仮オブジェクト。 */
	public Channel() {
		this(new ChannelRoster.Group(UUID.randomUUID(), "", null), 0, 0, 0, 0, 0, Map.of(), List.of(), false, 0);
	}

	public Channel(ChannelRoster.Group group) {
		this(group, 0, 0, 0, 0, 0, Map.of(), List.of(), false, 0);
	}

	private static Channel fromSaved(String name, long subs, long money, long totalViews, double flame, long banUntil, Map<String, Integer> typeUses,
			List<Video> videos, boolean started, int awards, Optional<UUID> id, Optional<UUID> owner, List<ChannelRoster.Member> members, Map<UUID, Integer> given) {
		ChannelRoster.Group g = new ChannelRoster.Group(id.orElseGet(UUID::randomUUID), name, owner.orElse(null));
		for (ChannelRoster.Member m : members) g.members.add(new ChannelRoster.Member(m.id, m.name));
		g.given.putAll(given);
		return new Channel(g, subs, money, totalViews, flame, banUntil, typeUses, videos, started, awards);
	}

	public Channel(ChannelRoster.Group group, long subs, long money, long totalViews, double flame, long banUntil, Map<String, Integer> typeUses, List<Video> videos,
			boolean started, int awards) {
		this.group = group;
		this.started = started;
		this.awards = awards;
		this.subs = subs;
		this.money = money;
		this.totalViews = totalViews;
		this.flame = flame;
		this.banUntil = banUntil;
		this.typeUses = new HashMap<>(typeUses);
		this.videos = new ArrayList<>(videos);
	}

	public String name() { return group.name; }

	/** 進捗（動画・登録者・お金）が何かあるか。やり直しの確認に使う。 */
	public boolean hasProgress() { return !videos.isEmpty() || subs > 0 || money > 0 || totalViews > 0; }

	/** BAN: 登録者・総再生・動画・所持金・再生ボタンの記録・炎上度をゼロに戻す（名前・メンバー・開始済みは残す。持ち物はここでは触らない）。 */
	public void resetForBan() {
		subs = 0;
		money = 0;
		totalViews = 0;
		flame = 0;
		banUntil = 0;
		awards = 0;
		group.given.clear();
		typeUses.clear();
		videos.clear();
	}

	public Video video(UUID id) {
		for (Video v : videos) if (v.id.equals(id)) return v;
		return null;
	}

	public boolean banned(long gameTime) { return banUntil > gameTime; }

	public boolean hasGrowing() {
		for (Video v : videos) if (v.growing()) return true;
		return false;
	}

	/** 古い動画から落として上限に収める（伸びている最中のものは残す）。 */
	public void trim() {
		while (videos.size() > MAX_VIDEOS) {
			int idx = -1;
			for (int i = 0; i < videos.size(); i++) if (!videos.get(i).growing()) { idx = i; break; }
			if (idx < 0) break;
			videos.remove(idx);
		}
	}
}
