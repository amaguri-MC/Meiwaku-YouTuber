package dev.meiwaku.channel.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** プレイヤー 1 人のチャンネル（サーバー保存）。 */
public final class Channel {
	public static final int MAX_VIDEOS = 100;

	public static final Codec<Channel> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.optionalFieldOf("name", "").forGetter(c -> c.name),
		Codec.LONG.optionalFieldOf("subs", 0L).forGetter(c -> c.subs),
		Codec.LONG.optionalFieldOf("money", 0L).forGetter(c -> c.money),
		Codec.LONG.optionalFieldOf("total_views", 0L).forGetter(c -> c.totalViews),
		Codec.DOUBLE.optionalFieldOf("flame", 0.0).forGetter(c -> c.flame),
		Codec.LONG.optionalFieldOf("ban_until", 0L).forGetter(c -> c.banUntil),
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("type_uses", Map.of()).forGetter(c -> c.typeUses),
		Video.CODEC.listOf().optionalFieldOf("videos", List.of()).forGetter(c -> c.videos),
		// 旧データ（start 導入前）のチャンネルは開始済みとして読む
		Codec.BOOL.optionalFieldOf("started", true).forGetter(c -> c.started),
		Codec.INT.optionalFieldOf("awards", 0).forGetter(c -> c.awards)
	).apply(i, Channel::new));
	public static final int AWARD_SILVER = 1, AWARD_GOLD = 2;

	public String name;
	public long subs;
	public long money;
	public long totalViews;
	/** 炎上度 0〜（100 でチャンネル停止）。 */
	public double flame;
	/** 停止が解ける game time（0 = 停止していない）。 */
	public long banUntil;
	/** 過去の動画で使ったネタの回数（PrankType.name() → 回数）。 */
	public final Map<String, Integer> typeUses;
	/** 古い順。 */
	public final List<Video> videos;
	/** /meiwaku start 済みか（新規チャンネルは false）。 */
	public boolean started;
	/** 授与済みの再生ボタン（AWARD_* のビット）。 */
	public int awards;

	public Channel() {
		this("", 0, 0, 0, 0, 0, Map.of(), List.of(), false, 0);
	}

	public Channel(String name, long subs, long money, long totalViews, double flame, long banUntil, Map<String, Integer> typeUses, List<Video> videos,
			boolean started, int awards) {
		this.started = started;
		this.awards = awards;
		this.name = name;
		this.subs = subs;
		this.money = money;
		this.totalViews = totalViews;
		this.flame = flame;
		this.banUntil = banUntil;
		this.typeUses = new HashMap<>(typeUses);
		this.videos = new ArrayList<>(videos);
	}

	public Video video(UUID id) {
		for (Video v : videos) if (v.id.equals(id)) return v;
		return null;
	}

	/** BAN: 登録者・総再生・動画・所持金・再生ボタンの記録・炎上度をゼロに戻す（名前と開始済みは残す。持ち物はここでは触らない）。 */
	public void resetForBan() {
		subs = 0;
		money = 0;
		totalViews = 0;
		flame = 0;
		banUntil = 0;
		awards = 0;
		typeUses.clear();
		videos.clear();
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
