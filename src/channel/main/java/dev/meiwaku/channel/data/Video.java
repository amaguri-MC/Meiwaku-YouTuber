package dev.meiwaku.channel.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meiwaku.channel.logic.CommentGenerator;
import dev.meiwaku.channel.logic.VideoScoring;
import dev.meiwaku.channel.logic.ViewGrowth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** アップされた動画 1 本（サーバー保存）。 */
public final class Video {
	public static final int FLAG_BUZZ = 1, FLAG_TRENDING_NOTIFIED = 2;

	/** 書き込まれるコメント（時刻付き）。 */
	public record Comment(String name, String text, int tick, int appear, int color) {
		public static final Codec<Comment> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("name").forGetter(Comment::name),
			Codec.STRING.fieldOf("text").forGetter(Comment::text),
			Codec.INT.fieldOf("tick").forGetter(Comment::tick),
			Codec.INT.fieldOf("appear").forGetter(Comment::appear),
			Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(Comment::color)
		).apply(i, Comment::new));

		public static Comment of(CommentGenerator.Comment c) { return new Comment(c.name(), c.text(), c.tick(), c.appearAge(), c.color()); }
	}

	public static final Codec<Video> CODEC = RecordCodecBuilder.create(i -> i.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(v -> v.id),
		Codec.STRING.fieldOf("title").forGetter(v -> v.title),
		UUIDUtil.CODEC.listOf().fieldOf("clips").forGetter(v -> v.clips),
		Codec.LONG.fieldOf("uploaded_ms").forGetter(v -> v.uploadedMs),
		Codec.INT.fieldOf("duration").forGetter(v -> v.durationTicks),
		Codec.LONG.fieldOf("final_views").forGetter(v -> v.finalViews),
		Codec.LONG.optionalFieldOf("final_yen", 0L).forGetter(v -> v.finalYen),
		Codec.INT.fieldOf("good_pct").forGetter(v -> v.goodPct),
		Codec.INT.fieldOf("final_subs").forGetter(v -> v.finalSubs),
		Codec.INT.fieldOf("age").forGetter(v -> v.age),
		Codec.LONG.fieldOf("views").forGetter(v -> v.views),
		Codec.LONG.fieldOf("paid_yen").forGetter(v -> v.paidYen),
		Codec.INT.fieldOf("got_subs").forGetter(v -> v.gotSubs),
		Codec.INT.optionalFieldOf("flags", 0).forGetter(v -> v.flags),
		Comment.CODEC.listOf().optionalFieldOf("comments", List.of()).forGetter(v -> v.comments),
		Codec.STRING.optionalFieldOf("uploader", "").forGetter(v -> v.uploader)
	).apply(i, Video::new));

	public final UUID id;
	public final String title;
	public final List<UUID> clips;
	public final long uploadedMs;
	public final int durationTicks;
	/** 最終再生数（伸びきったときの値）。 */
	public final long finalViews;
	/** この動画で稼ぐお金の最終値（円）。再生数の伸びに合わせて払い出す。 */
	public final long finalYen;
	/** 高評価率（%）。 */
	public final int goodPct;
	/** この動画で増える登録者の最終値。 */
	public final int finalSubs;
	/** アップからの経過 tick（サーバー tick 基準。伸びきるまで増える）。 */
	public int age;
	/** 今の再生数。 */
	public long views;
	/** 払い出し済みのお金（円）。 */
	public long paidYen;
	/** 反映済みの登録者増。 */
	public int gotSubs;
	public int flags;
	public final List<Comment> comments;
	/** 投稿した人（撮った人）の名前。旧データは空。 */
	public final String uploader;

	public Video(UUID id, String title, List<UUID> clips, long uploadedMs, int durationTicks, long finalViews, long finalYen, int goodPct,
			int finalSubs, int age, long views, long paidYen, int gotSubs, int flags, List<Comment> comments, String uploader) {
		this.uploader = uploader == null ? "" : uploader;
		this.id = id;
		this.title = title;
		this.clips = new ArrayList<>(clips);
		this.uploadedMs = uploadedMs;
		this.durationTicks = durationTicks;
		this.finalViews = finalViews;
		this.finalYen = finalYen;
		this.goodPct = goodPct;
		this.finalSubs = finalSubs;
		this.age = age;
		this.views = views;
		this.paidYen = paidYen;
		this.gotSubs = gotSubs;
		this.flags = flags;
		this.comments = new ArrayList<>(comments);
	}

	public boolean growing() { return ViewGrowth.growing(age); }

	public boolean buzz() { return (flags & FLAG_BUZZ) != 0; }

	/** 今の高評価数。 */
	public long likes() {
		return Math.round(VideoScoring.likesFor(finalViews, goodPct / 100.0) * ViewGrowth.fraction(age));
	}

	/** 今見えているコメント数。 */
	public int visibleComments() {
		int n = 0;
		for (Comment c : comments) if (c.appear() <= age) n++;
		return n;
	}
}
