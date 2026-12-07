package dev.meiwaku.channel.net;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/** サーバー → クライアント: 画面に出す内容まるごと（チャンネル・手持ちのクリップ・ショップ）。 */
public record Snapshot(String channelName, long subs, long money, long totalViews, int flamePct, int banSeconds,
		List<ClipInfo> clips, List<VideoInfo> videos, List<ShopInfo> shop, String message, boolean ok, int awards,
		List<MemberInfo> members, List<String> nearby, boolean owner, boolean hasChannel) {

	/** 手持ちのSDカードに入っているクリップ。tags は採点・タイトル用（上限あり）。 */
	public record ClipInfo(UUID id, int card, int duration, int selfie, int talk, List<TagInfo> tags) {}

	public record TagInfo(String type, int tick, float intensity, boolean onCamera, String detail) {}

	public record VideoInfo(UUID id, String title, long views, long likes, int goodPct, boolean growing, boolean trending,
			int ageSeconds, int comments, String uploader) {}

	/** チャンネルのメンバー。 */
	public record MemberInfo(String name, boolean online, boolean owner) {}

	public record ShopInfo(String id, int price) {}

	public record CommentLine(String name, String text, int color) {}

	private static final int MAX_CLIPS = 64, MAX_TAGS = 120, MAX_VIDEOS = 100, MAX_SHOP = 40, MAX_MEMBERS = 16, MAX_NEARBY = 16;

	public void write(FriendlyByteBuf b) {
		b.writeUtf(channelName, 64);
		b.writeVarLong(subs);
		b.writeVarLong(money);
		b.writeVarLong(totalViews);
		b.writeVarInt(flamePct);
		b.writeVarInt(banSeconds);
		int nc = Math.min(MAX_CLIPS, clips.size());
		b.writeVarInt(nc);
		for (int i = 0; i < nc; i++) {
			ClipInfo c = clips.get(i);
			b.writeUUID(c.id());
			b.writeVarInt(c.card());
			b.writeVarInt(c.duration());
			b.writeVarInt(c.selfie());
			b.writeVarInt(c.talk());
			int nt = Math.min(MAX_TAGS, c.tags().size());
			b.writeVarInt(nt);
			for (int j = 0; j < nt; j++) {
				TagInfo t = c.tags().get(j);
				b.writeUtf(t.type(), 48);
				b.writeVarInt(t.tick());
				b.writeFloat(t.intensity());
				b.writeBoolean(t.onCamera());
				b.writeUtf(t.detail(), 48);
			}
		}
		int nv = Math.min(MAX_VIDEOS, videos.size());
		b.writeVarInt(nv);
		for (int i = 0; i < nv; i++) {
			VideoInfo v = videos.get(i);
			b.writeUUID(v.id());
			b.writeUtf(v.title(), 160);
			b.writeVarLong(v.views());
			b.writeVarLong(v.likes());
			b.writeVarInt(v.goodPct());
			b.writeBoolean(v.growing());
			b.writeBoolean(v.trending());
			b.writeVarInt(v.ageSeconds());
			b.writeVarInt(v.comments());
			b.writeUtf(v.uploader(), 48);
		}
		int ns = Math.min(MAX_SHOP, shop.size());
		b.writeVarInt(ns);
		for (int i = 0; i < ns; i++) {
			b.writeUtf(shop.get(i).id(), 64);
			b.writeVarInt(shop.get(i).price());
		}
		b.writeUtf(message, 200);
		b.writeBoolean(ok);
		b.writeVarInt(awards);
		int nm = Math.min(MAX_MEMBERS, members.size());
		b.writeVarInt(nm);
		for (int i = 0; i < nm; i++) {
			b.writeUtf(members.get(i).name(), 48);
			b.writeBoolean(members.get(i).online());
			b.writeBoolean(members.get(i).owner());
		}
		int nn = Math.min(MAX_NEARBY, nearby.size());
		b.writeVarInt(nn);
		for (int i = 0; i < nn; i++) b.writeUtf(nearby.get(i), 48);
		b.writeBoolean(owner);
		b.writeBoolean(hasChannel);
	}

	public static Snapshot read(FriendlyByteBuf b) {
		String name = b.readUtf(64);
		long subs = b.readVarLong(), money = b.readVarLong(), views = b.readVarLong();
		int flame = b.readVarInt(), ban = b.readVarInt();
		int nc = b.readVarInt();
		List<ClipInfo> clips = new ArrayList<>(nc);
		for (int i = 0; i < nc; i++) {
			UUID id = b.readUUID();
			int card = b.readVarInt(), dur = b.readVarInt(), selfie = b.readVarInt(), talk = b.readVarInt();
			int nt = b.readVarInt();
			List<TagInfo> tags = new ArrayList<>(nt);
			for (int j = 0; j < nt; j++) tags.add(new TagInfo(b.readUtf(48), b.readVarInt(), b.readFloat(), b.readBoolean(), b.readUtf(48)));
			clips.add(new ClipInfo(id, card, dur, selfie, talk, tags));
		}
		int nv = b.readVarInt();
		List<VideoInfo> videos = new ArrayList<>(nv);
		for (int i = 0; i < nv; i++)
			videos.add(new VideoInfo(b.readUUID(), b.readUtf(160), b.readVarLong(), b.readVarLong(), b.readVarInt(),
				b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readUtf(48)));
		int ns = b.readVarInt();
		List<ShopInfo> shop = new ArrayList<>(ns);
		for (int i = 0; i < ns; i++) shop.add(new ShopInfo(b.readUtf(64), b.readVarInt()));
		String msg = b.readUtf(200);
		boolean ok = b.readBoolean();
		int awards = b.readVarInt();
		int nm = b.readVarInt();
		List<MemberInfo> members = new ArrayList<>(nm);
		for (int i = 0; i < nm; i++) members.add(new MemberInfo(b.readUtf(48), b.readBoolean(), b.readBoolean()));
		int nn = b.readVarInt();
		List<String> nearby = new ArrayList<>(nn);
		for (int i = 0; i < nn; i++) nearby.add(b.readUtf(48));
		boolean owner = b.readBoolean(), hasChannel = b.readBoolean();
		return new Snapshot(name, subs, money, views, flame, ban, clips, videos, shop, msg, ok, awards, members, nearby, owner, hasChannel);
	}

	public static void writeLines(FriendlyByteBuf b, List<CommentLine> lines) {
		int n = Math.min(120, lines.size());
		b.writeVarInt(n);
		for (int i = 0; i < n; i++) {
			b.writeUtf(lines.get(i).name(), 64);
			b.writeUtf(lines.get(i).text(), 120);
			b.writeInt(lines.get(i).color());
		}
	}

	public static List<CommentLine> readLines(FriendlyByteBuf b) {
		int n = b.readVarInt();
		List<CommentLine> out = new ArrayList<>(n);
		for (int i = 0; i < n; i++) out.add(new CommentLine(b.readUtf(64), b.readUtf(120), b.readInt()));
		return out;
	}
}
