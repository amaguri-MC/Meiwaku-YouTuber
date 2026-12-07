package dev.meiwaku.channel;

import dev.meiwaku.channel.data.Channel;
import dev.meiwaku.channel.data.ChannelData;
import dev.meiwaku.channel.data.Video;
import dev.meiwaku.channel.logic.ChannelBalance;
import dev.meiwaku.channel.logic.ChannelRoster;
import dev.meiwaku.channel.logic.CommentGenerator;
import dev.meiwaku.channel.logic.ShopCatalog;
import dev.meiwaku.channel.logic.TitleGenerator;
import dev.meiwaku.channel.logic.VideoScoring;
import dev.meiwaku.channel.logic.ViewGrowth;
import dev.meiwaku.channel.net.ChannelPayloads;
import dev.meiwaku.channel.net.ChannelPayloads.Telop;
import dev.meiwaku.channel.net.Snapshot;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.MeiwakuComponents;
import dev.meiwaku.core.api.ReplayApi;
import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.core.replay.RecordingStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/** チャンネルのサーバー側ロジック: 画面を開く・アップ・視聴・購入・再生数の伸び・通知。 */
public final class ChannelService {
	/** 開いている画面。pc=false はスマホ。 */
	private record Session(boolean pc, ResourceKey<Level> dim, BlockPos pos) {}

	private static final Map<UUID, Session> VIEWERS = new HashMap<>();
	/** クリップの Header キャッシュ（ファイルを毎回読まない）。 */
	private static final Map<UUID, Recording.Header> HEADERS = new ConcurrentHashMap<>();

	// ------------------------------------------------------------------ 開く

	public static void openPc(ServerPlayer p, BlockPos pos) {
		Session s = new Session(true, p.level().dimension(), pos);
		VIEWERS.put(p.getUUID(), s);
		syncName(p);
		boolean ready = ChannelData.get(p.level().getServer()).ofOrBlank(p.getUUID()).started || p.isCreative();
		send(p, true, s, ready ? "" : NOT_STARTED, ready);
	}

	private static final String NOT_STARTED = "/meiwaku start で始めよう！（始めるまでアップロードと買い物はできません）";

	/** 名簿に残す名前を最新にする。 */
	static void syncName(ServerPlayer p) {
		ChannelData data = ChannelData.get(p.level().getServer());
		ChannelRoster.Group g = data.roster().groupOf(p.getUUID());
		if (g != null && !p.getName().getString().equals(g.nameOf(p.getUUID()))) {
			g.rename(p.getUUID(), p.getName().getString());
			data.setDirty();
		}
	}

	public static void openPhone(ServerPlayer p) {
		syncName(p);
		Session s = new Session(false, p.level().dimension(), BlockPos.ZERO);
		VIEWERS.put(p.getUUID(), s);
		send(p, true, s, "", true);
	}

	private static void send(ServerPlayer p, boolean open, Session s, String msg, boolean ok) {
		ServerPlayNetworking.send(p, new ChannelPayloads.State(open, s.pc(), snapshot(p, s, msg, ok)));
	}

	private static void update(ServerPlayer p, String msg, boolean ok) {
		Session s = VIEWERS.get(p.getUUID());
		if (s != null) send(p, false, s, msg, ok);
	}

	// ------------------------------------------------------------------ 画面の中身

	private static Snapshot snapshot(ServerPlayer p, Session s, String msg, boolean ok) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		Channel ch = data.ofOrBlank(p.getUUID());
		int ban = 0;  // 時間で待たされる停止は廃止（BAN は即リセット）

		List<Snapshot.ClipInfo> clips = new ArrayList<>();
		if (s.pc()) {
			int card = 0;
			Inventory inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack st = inv.getItem(i);
				if (st.isEmpty()) continue;
				List<UUID> ids = st.get(MeiwakuComponents.CLIPS);
				if (ids == null || ids.isEmpty()) continue;
				card++;
				for (UUID id : ids) {
					Recording.Header h = header(server, id);
					if (h == null) continue;
					List<Snapshot.TagInfo> tags = new ArrayList<>();
					for (Recording.PrankTag t : h.tags())
						tags.add(new Snapshot.TagInfo(t.type(), t.tick(), t.intensity(), t.onCamera(), t.detail() == null ? "" : t.detail()));
					clips.add(new Snapshot.ClipInfo(id, card, h.durationTicks(), h.selfieTicks(), h.talkTicks(), tags));
				}
			}
		}

		List<Snapshot.VideoInfo> videos = new ArrayList<>();
		for (int i = ch.videos.size() - 1; i >= 0; i--) {  // 新しい順
			Video v = ch.videos.get(i);
			boolean trending = (v.flags & Video.FLAG_TRENDING_NOTIFIED) != 0 && v.growing();
			int ageSec = (int) Math.max(0, (System.currentTimeMillis() - v.uploadedMs) / 1000L);
			videos.add(new Snapshot.VideoInfo(v.id, v.title, v.views, v.likes(), v.goodPct, v.growing(), trending, ageSec, v.visibleComments(), v.uploader));
		}

		List<Snapshot.ShopInfo> shop = new ArrayList<>();
		if (s.pc()) {
			for (ShopCatalog.Entry e : ShopCatalog.ENTRIES) {
				Identifier id = Meiwaku.id(e.id());
				if (BuiltInRegistries.ITEM.containsKey(id)) shop.add(new Snapshot.ShopInfo(e.id(), e.price()));
			}
		}
		boolean has = data.of(p.getUUID()) != null;
		List<Snapshot.MemberInfo> members = new ArrayList<>();
		List<String> nearby = new ArrayList<>();
		if (has) {
			for (ChannelRoster.Member m : ch.group.members)
				members.add(new Snapshot.MemberInfo(m.name.isEmpty() ? "？" : m.name, server.getPlayerList().getPlayer(m.id) != null, ch.group.isOwner(m.id)));
			for (ServerPlayer o : server.getPlayerList().getPlayers()) {
				if (o == p || o.level() != p.level() || o.distanceToSqr(p) > 20 * 20) continue;
				if (data.roster().groupOf(o.getUUID()) != null) continue;  // もう他のチャンネルに入っている人は招待できない
				nearby.add(o.getName().getString());
			}
		}
		String cname = has ? ch.name() : "（まだチャンネルがありません）";
		return new Snapshot(cname, ch.subs, ch.money, ch.totalViews, (int) Math.round(ch.flame), ban, clips, videos, shop, msg, ok, ch.awards,
			members, nearby, has && ch.group.isOwner(p.getUUID()), has);
	}

	private static Recording.Header header(MinecraftServer server, UUID id) {
		Recording.Header h = HEADERS.get(id);
		if (h != null) return h;
		h = RecordingStore.header(server, id).orElse(null);
		if (h != null) HEADERS.put(id, h);
		return h;
	}

	// ------------------------------------------------------------------ 画面からの操作

	public static void onAction(ServerPlayer p, ChannelPayloads.Action a) {
		Session s = VIEWERS.get(p.getUUID());
		if (a.op() == ChannelPayloads.OP_CLOSE) {
			VIEWERS.remove(p.getUUID());
			return;
		}
		if (s == null) return;
		switch (a.op()) {
			case ChannelPayloads.OP_REFRESH -> update(p, "", true);
			case ChannelPayloads.OP_PREVIEW -> preview(p, s, a.a());
			case ChannelPayloads.OP_UPLOAD -> upload(p, s, a.a(), a.b());
			case ChannelPayloads.OP_WATCH -> watch(p, a.a());
			case ChannelPayloads.OP_COMMENTS -> comments(p, a.a());
			case ChannelPayloads.OP_BUY -> buy(p, s, a.a(), a.n());
			case ChannelPayloads.OP_INVITE -> ChannelMembership.inviteByName(p, a.a());
			default -> { }
		}
	}

	/** PC の近くにいるか（アップ・購入はPCでだけ）。 */
	private static boolean atPc(ServerPlayer p, Session s) {
		if (!s.pc()) return false;
		if (p.level().dimension() != s.dim()) return false;
		if (s.pos().distSqr(p.blockPosition()) > 100) return false;
		return p.level().getBlockState(s.pos()).is(ChannelRegistry.UPLOAD_PC);
	}

	private static UUID parse(String s) {
		try { return UUID.fromString(s.trim()); } catch (IllegalArgumentException e) { return null; }
	}

	/** 手持ちのSDカードに入っているクリップID。 */
	private static Set<UUID> carriedClips(ServerPlayer p) {
		Set<UUID> out = new HashSet<>();
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			List<UUID> ids = inv.getItem(i).get(MeiwakuComponents.CLIPS);
			if (ids != null) out.addAll(ids);
		}
		return out;
	}

	private static void preview(ServerPlayer p, Session s, String clip) {
		UUID id = parse(clip);
		if (id == null || !atPc(p, s) || !carriedClips(p).contains(id)) { update(p, "そのクリップは確認できません", false); return; }
		ReplayApi api = ReplayApi.get();
		if (api == null) { update(p, "リプレイ機能が読み込まれていません", false); return; }
		VIEWERS.remove(p.getUUID());
		api.watch(p, new ReplayApi.WatchRequest("確認再生", -1, List.of(id), List.of()));
	}

	private static void watch(ServerPlayer p, String vid) {
		UUID id = parse(vid);
		Channel ch = ChannelData.get(p.level().getServer()).ofOrBlank(p.getUUID());
		Video v = id == null ? null : ch.video(id);
		if (v == null) { update(p, "その動画は見つかりません", false); return; }
		ReplayApi api = ReplayApi.get();
		if (api == null) { update(p, "リプレイ機能が読み込まれていません", false); return; }
		List<ReplayApi.TimedComment> timed = new ArrayList<>();
		for (Video.Comment c : v.comments) if (c.appear() <= v.age) timed.add(new ReplayApi.TimedComment(c.tick(), c.name() + "：" + c.text(), c.color()));
		timed.sort(Comparator.comparingInt(ReplayApi.TimedComment::tick));
		VIEWERS.remove(p.getUUID());
		api.watch(p, new ReplayApi.WatchRequest(v.title, v.views, List.copyOf(v.clips), timed));
	}

	private static void comments(ServerPlayer p, String vid) {
		UUID id = parse(vid);
		Channel ch = ChannelData.get(p.level().getServer()).ofOrBlank(p.getUUID());
		Video v = id == null ? null : ch.video(id);
		if (v == null) return;
		List<Video.Comment> vis = new ArrayList<>();
		for (Video.Comment c : v.comments) if (c.appear() <= v.age) vis.add(c);
		vis.sort(Comparator.comparingInt(Video.Comment::appear).reversed());  // 新しい書き込みが上
		List<Snapshot.CommentLine> lines = new ArrayList<>();
		for (Video.Comment c : vis) {
			lines.add(new Snapshot.CommentLine(c.name(), c.text(), c.color()));
			if (lines.size() >= 100) break;
		}
		ServerPlayNetworking.send(p, new ChannelPayloads.Comments(v.id, lines));
	}

	// ------------------------------------------------------------------ アップロード

	private static void upload(ServerPlayer p, Session s, String rawTitle, String csv) {
		MinecraftServer server = p.level().getServer();
		if (!atPc(p, s)) { update(p, "アップロードはPCの前でだけできます", false); return; }
		ChannelData data = ChannelData.get(server);
		Channel ch = p.isCreative() ? data.ensure(p.getUUID(), p.getName().getString()) : data.of(p.getUUID());
		long now = server.overworld().getGameTime();
		if (ch == null || (!ch.started && !p.isCreative())) { update(p, NOT_STARTED, false); return; }
		String who = p.getName().getString();

		Set<UUID> chosen = new LinkedHashSet<>();
		if (!csv.isBlank()) for (String part : csv.split(",")) {
			UUID id = parse(part);
			if (id != null) chosen.add(id);
			if (chosen.size() >= 64) break;
		}
		if (chosen.isEmpty()) { update(p, "アップロードするクリップを選んでください", false); return; }
		Set<UUID> carried = carriedClips(p);
		List<Recording.Header> headers = new ArrayList<>();
		for (UUID id : chosen) {
			Recording.Header h = carried.contains(id) ? header(server, id) : null;
			if (h == null) { update(p, "クリップが見つかりません（SDカードを持っていますか？）", false); return; }
			headers.add(h);
		}

		// --- 採点 ---
		UUID vid = UUID.randomUUID();
		long seed = vid.getMostSignificantBits() ^ vid.getLeastSignificantBits();
		VideoScoring.Result r = VideoScoring.score(new VideoScoring.Input(headers, ch.subs, ch.typeUses, seed, VideoScoring.DEFAULT_BUZZ_CHANCE, ch.flame));
		List<VideoScoring.Tag> tags = VideoScoring.mergeTags(headers);
		boolean repeated = false;
		for (Map.Entry<String, Integer> e : r.typeCounts().entrySet())
			if (ch.typeUses.getOrDefault(e.getKey(), 0) >= 3) repeated = true;
		double talkRatio = r.durationTicks() > 0 ? Math.min(1.0, headers.stream().mapToInt(Recording.Header::talkTicks).sum() / (double) r.durationTicks()) : 0;
		List<CommentGenerator.Comment> gen = CommentGenerator.generate(new CommentGenerator.Input(tags, Math.max(20, r.durationTicks()),
			r.views(), r.buzz(), r.flameGain(), r.goodRate(), talkRatio, r.score(), repeated, ch.subs, seed));
		List<Video.Comment> comments = new ArrayList<>();
		for (CommentGenerator.Comment c : gen) comments.add(Video.Comment.of(c));

		String title = rawTitle == null ? "" : rawTitle.strip();
		if (title.isEmpty()) title = TitleGenerator.generate(tags, tags.isEmpty() && talkRatio > 0.3, (int) (seed & 0x7fffffff));
		if (title.length() > 60) title = title.substring(0, 60);

		Video v = new Video(vid, title, new ArrayList<>(chosen), System.currentTimeMillis(), r.durationTicks(), r.views(), r.money(),
			(int) Math.round(r.goodRate() * 100), (int) Math.min(Integer.MAX_VALUE, r.subscribersGained()), 0, 0, 0, 0,
			r.buzz() ? Video.FLAG_BUZZ : 0, comments, who);
		ch.videos.add(v);
		ch.trim();
		for (Map.Entry<String, Integer> e : r.typeCounts().entrySet()) ch.typeUses.merge(e.getKey(), e.getValue(), Integer::sum);
		double flameBefore = ch.flame;
		ch.flame = ChannelBalance.flameAfterUpload(ch.flame, r.flameGain());

		// --- SDカードを空にする（選んだクリップを抜く） ---
		clearClips(p, chosen, headers);

		playSound(p, ChannelRegistry.SND_FANFARE, 1.0F);
		telop(p, "アップロード完了！ 『" + shorten(title, 18) + "』", Telop.UPLOADED);
		for (ServerPlayer m : onlineMembers(server, ch))
			if (m != p) telop(m, who + " が動画を投稿！ 『" + shorten(title, 14) + "』", Telop.INFO);

		String msg = "アップロードしました！ 再生数が伸びるのを待とう";
		boolean ok = true;
		if (ch.flame >= VideoScoring.BAN_FLAME) {
			// 時間で待たされる停止はなし。即 BAN → チャンネルを最初から → 少し後に「再デビュー！」
			ch.resetForBan();
			REDEBUT.put(ch.group.id, now + REDEBUT_DELAY_TICKS);
			msg = "チャンネルが停止されました…最初からやり直し！";
			ok = false;
			for (ServerPlayer m : onlineMembers(server, ch)) {
				playSound(m, ChannelRegistry.SND_BAN, 1.0F);
				celebrate(m, "このチャンネルは停止されました", "登録者・再生数・動画・所持金がリセットされます", ChannelPayloads.Celebrate.BAN);
			}
			server.getPlayerList().broadcastSystemMessage(
				Component.literal("【速報】" + ch.name() + " が炎上でチャンネル停止になりました"), false);
		} else {
			if (r.flameGain() < 0)
				for (ServerPlayer m : onlineMembers(server, ch)) telop(m, "好感度アップ！ 炎上度 " + Math.round(flameBefore) + "% → " + Math.round(ch.flame) + "%", Telop.UNBAN);
			int lv = ChannelBalance.warnLevelCrossed(flameBefore, ch.flame);
			if (lv > 0) for (ServerPlayer m : onlineMembers(server, ch)) warn(m, lv);
		}
		data.setDirty();
		update(p, msg, ok);
		refreshViewers(server, ch, p);
	}

	/** BAN 後の再デビュー予定（チャンネル ID → game time）。 */
	private static final Map<UUID, Long> REDEBUT = new ConcurrentHashMap<>();
	private static final long REDEBUT_DELAY_TICKS = 100;

	/** 炎上度が 50 / 80 / 95% を越えた時の段階警告（テロップ + スマホ通知）。 */
	private static void warn(ServerPlayer p, int level) {
		String head = level == 1 ? "炎上注意報" : level == 2 ? "炎上警報" : "BAN寸前！好感度を回復しよう";
		String how = level == 3 ? "ゴミ拾い・人助け・片付けを撮ってアップ！" : "ゴミ拾い・人助け・片付けを動画に撮ってアップすると好感度が戻るよ";
		telop(p, head, Telop.WARN);
		playSound(p, ChannelRegistry.SND_BAN, 0.6F);
		p.sendSystemMessage(Component.literal("【スマホ通知】" + head + "（炎上度 " + (int) ChannelBalance.WARN_FLAME[level - 1] + "% 超え） " + how), false);
	}

	/** 選んだクリップをSDカードから抜く。全部抜ければ空のカードになる。 */
	private static void clearClips(ServerPlayer p, Set<UUID> chosen, List<Recording.Header> headers) {
		Map<UUID, Integer> dur = new HashMap<>();
		for (Recording.Header h : headers) dur.put(h.id(), h.durationTicks());
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.isEmpty()) continue;
			List<UUID> ids = st.get(MeiwakuComponents.CLIPS);
			if (ids == null || ids.isEmpty()) continue;
			List<UUID> rest = new ArrayList<>();
			int removed = 0;
			for (UUID id : ids) {
				if (chosen.contains(id)) removed += dur.getOrDefault(id, 0);
				else rest.add(id);
			}
			if (removed == 0 && rest.size() == ids.size()) continue;
			st.set(MeiwakuComponents.CLIPS, List.copyOf(rest));
			Integer used = st.get(MeiwakuComponents.USED_TICKS);
			st.set(MeiwakuComponents.USED_TICKS, rest.isEmpty() ? 0 : Math.max(0, (used == null ? 0 : used) - removed));
		}
	}

	// ------------------------------------------------------------------ ショップ

	private static void buy(ServerPlayer p, Session s, String itemId, int count) {
		if (!atPc(p, s)) { update(p, "買い物はPCの前でだけできます", false); return; }
		int price = ShopCatalog.price(itemId);
		Identifier id = Meiwaku.id(itemId);
		if (price < 0 || !BuiltInRegistries.ITEM.containsKey(id)) { update(p, "その商品は売っていません", false); return; }
		int n = Math.max(1, Math.min(10, count));
		ChannelData data = ChannelData.get(p.level().getServer());
		Channel ch = p.isCreative() ? data.ensure(p.getUUID(), p.getName().getString()) : data.of(p.getUUID());
		if (ch == null || (!ch.started && !p.isCreative())) { update(p, NOT_STARTED, false); return; }
		long cost = (long) price * n;
		if (ch.money < cost) { update(p, "お金が足りません（あと " + ViewGrowth.comma(cost - ch.money) + "円）", false); return; }
		Item item = BuiltInRegistries.ITEM.getValue(id);
		ItemStack stack = new ItemStack(item, n);
		ch.money -= cost;
		data.setDirty();
		if (!p.getInventory().add(stack) || !stack.isEmpty()) p.drop(stack, false);
		playSound(p, ChannelRegistry.SND_COIN, 1.0F);
		update(p, "買いました！ -" + ViewGrowth.comma(cost) + "円（チャンネルのお金から）", true);
		MinecraftServer srv = p.level().getServer();
		String what = p.getName().getString() + " が " + n + "個 買い物（-" + ViewGrowth.comma(cost) + "円）";
		for (ServerPlayer m : onlineMembers(srv, ch)) if (m != p) telop(m, what, Telop.MONEY);
		refreshViewers(srv, ch, p);
	}

	// ------------------------------------------------------------------ 毎 tick（1 秒ごと）

	static void tick(MinecraftServer server) {
		int t = server.getTickCount();
		if (t % 20 != 0) return;
		ChannelData data = ChannelData.get(server);
		long now = server.overworld().getGameTime();
		boolean dirty = false;
		for (Channel ch : data.all()) {
			List<ServerPlayer> online = onlineMembers(server, ch);
			// 再生数の伸び
			if (ch.hasGrowing()) {
				growVideos(ch, online);
				dirty = true;
			}
			// 再生ボタン（登録者 10 万人・100 万人）。到達の瞬間にオンラインのメンバー全員へ 1 個ずつ。オフラインの人はログイン時
			int beforeAwards = ch.awards;
			updateAwards(ch, online);
			if (ch.awards != beforeAwards) dirty = true;
			// 炎上度は時間ではほぼ減らない（ごくゆっくり。回復の主役は「良いことの動画」）
			if (ch.flame > 0) {
				ch.flame = Math.max(0.0, ch.flame - ChannelBalance.FLAME_DECAY_PER_SECOND);
				dirty = true;
			}
			// BAN 後の再デビュー
			Long due = REDEBUT.get(ch.group.id);
			if (due != null && now >= due && !online.isEmpty()) {
				REDEBUT.remove(ch.group.id);
				for (ServerPlayer m : online) {
					playSound(m, ChannelRegistry.SND_FANFARE, 1.0F);
					celebrate(m, "再デビュー！", "ゼロからもう一回。今度は好感度も大事に", ChannelPayloads.Celebrate.START);
					update(m, "再デビューしました！", true);
				}
			}
		}
		if (dirty) data.setDirty();
		// 開いている画面の更新（3 秒ごと）
		if (t % 60 == 0 && !VIEWERS.isEmpty()) {
			for (Iterator<Map.Entry<UUID, Session>> it = VIEWERS.entrySet().iterator(); it.hasNext();) {
				Map.Entry<UUID, Session> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null) { it.remove(); continue; }
				Channel ch = data.of(e.getKey());
				if (ch != null && ch.hasGrowing()) send(p, false, e.getValue(), "", true);
			}
		}
	}

	private static void growVideos(Channel ch, List<ServerPlayer> online) {
		int sent = 0;
		for (Video v : ch.videos) {
			if (!v.growing()) continue;
			v.age = Math.min(ViewGrowth.GROW_TICKS, v.age + 20);
			long before = v.views;
			long after = ViewGrowth.viewsAt(v.finalViews, v.age);
			v.views = after;
			ch.totalViews += after - before;
			// お金（1 再生 0.5 円）
			long target = Math.round(v.finalYen * ViewGrowth.fraction(v.age));
			if (target > v.paidYen) { ch.money += target - v.paidYen; v.paidYen = target; }
			// 登録者
			int subTarget = (int) Math.round(v.finalSubs * ViewGrowth.fraction(v.age));
			if (subTarget > v.gotSubs) {
				long oldSubs = ch.subs;
				ch.subs += subTarget - v.gotSubs;
				v.gotSubs = subTarget;
				if (!online.isEmpty() && sent < 3) {
					List<Long> crossed = ViewGrowth.crossed(ViewGrowth.SUB_MILESTONES, oldSubs, ch.subs);
					if (!crossed.isEmpty()) { telopAll(online, "登録者 " + ViewGrowth.comma(crossed.get(crossed.size() - 1)) + "人突破！", Telop.SUBS); sent++; }
				}
			}
			if (online.isEmpty() || sent >= 3) continue;
			// 急上昇
			if ((v.flags & Video.FLAG_TRENDING_NOTIFIED) == 0 && ViewGrowth.trendingReached(v.finalViews, v.buzz(), v.age)) {
				v.flags |= Video.FLAG_TRENDING_NOTIFIED;
				telopAll(online, "急上昇ランキング入り！ 『" + shorten(v.title, 14) + "』", Telop.TREND);
				sent++;
				continue;
			}
			// 再生数の節目
			List<Long> crossed = ViewGrowth.crossed(ViewGrowth.VIEW_MILESTONES, before, after);
			if (!crossed.isEmpty()) {
				telopAll(online, "『" + shorten(v.title, 12) + "』 " + ViewGrowth.milestoneText(crossed.get(crossed.size() - 1)), Telop.VIEWS);
				sent++;
			}
		}
	}

	// ------------------------------------------------------------------ 開始・授与

	/**
	 * /meiwaku start。
	 * - どこにも入っていない: 自分のチャンネル（名前は「プレイヤー名ch」）を作って開始。
	 * - 他の人のチャンネルのメンバー: チャンネルはそのまま。持ち物（カメラ・SD・スマホ）だけ渡して家へ。
	 * - 自分がオーナー: 進捗があるなら確認（クリック）を挟んで初期化。進捗が無ければそのまま開始。
	 */
	static void start(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		Channel ch = data.of(p.getUUID());
		if (ch != null && ch.group.isOwner(p.getUUID()) && ch.hasProgress()) {
			p.sendSystemMessage(Component.literal("【確認】チャンネル「" + ch.name() + "」を最初からやり直す？（登録者・動画・所持金・再生ボタンの記録が消えます） ")
				.append(Component.literal("[はい、最初から]").withStyle(st -> st.withColor(0xFF5555).withBold(true)
					.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/meiwaku start confirm")))), false);
			return;
		}
		beginAs(p, false);
	}

	/** /meiwaku start confirm: オーナーがチャンネルを初期化して始める。 */
	static void startConfirmed(ServerPlayer p) {
		ChannelData data = ChannelData.get(p.level().getServer());
		Channel ch = data.of(p.getUUID());
		if (ch == null || !ch.group.isOwner(p.getUUID())) { p.sendSystemMessage(Component.literal("チャンネルのオーナーだけがやり直せます"), false); return; }
		beginAs(p, true);
	}

	private static void beginAs(ServerPlayer p, boolean wipe) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		Channel ch = data.ensure(p.getUUID(), p.getName().getString());
		boolean owner = ch.group.isOwner(p.getUUID());
		boolean fresh = !ch.started;
		if (wipe) {
			ch.resetForBan();
			REDEBUT.remove(ch.group.id);
		}
		ch.started = true;
		data.setDirty();
		p.getInventory().clearContent();
		give(p, "camera");
		give(p, "sd_card");
		give(p, "smartphone");
		p.setGameMode(GameType.SURVIVAL);
		// 街のスタート地点があればそこへ。MapApi 未登録・スタート地点なしならその場で始める
		dev.meiwaku.core.api.MapApi map = dev.meiwaku.core.api.MapApi.get();
		if (map != null) {
			map.startPoint(p.level()).ifPresent(v -> p.teleportTo(v.x, v.y, v.z));
		}
		playSound(p, ChannelRegistry.SND_FANFARE, 1.0F);
		if (owner || wipe || fresh) {
			celebrate(p, "迷惑系YouTuber デビュー！", "チャンネル「" + ch.name() + "」で、まずはカメラで撮影しよう", ChannelPayloads.Celebrate.START);
			update(p, "チャンネルを開設しました！", true);
		} else {
			celebrate(p, "チャンネル「" + ch.name() + "」に合流！", "みんなで稼ごう。まずはカメラで撮影しよう", ChannelPayloads.Celebrate.START);
			update(p, "チャンネルに合流しました！", true);
		}
		if (wipe) refreshViewers(server, ch, p);
		giveJoinAwards(p, ch);
	}

	private static void give(ServerPlayer p, String id) {
		Identifier key = Meiwaku.id(id);
		if (!BuiltInRegistries.ITEM.containsKey(key)) { Meiwaku.LOG.warn("channel: item {} is not registered yet", key); return; }
		giveStack(p, new ItemStack(BuiltInRegistries.ITEM.getValue(key), 1));
	}

	private static void giveStack(ServerPlayer p, ItemStack stack) {
		if (!p.getInventory().add(stack) || !stack.isEmpty()) p.drop(stack, false);
	}

	/** 登録者数が節目に届いたら、オンラインのメンバー全員に再生ボタンを 1 個ずつ。 */
	private static void updateAwards(Channel ch, List<ServerPlayer> online) {
		int newBits = 0;
		if ((ch.awards & Channel.AWARD_SILVER) == 0 && ch.subs >= ChannelBalance.SILVER_SUBS) newBits |= Channel.AWARD_SILVER;
		if ((ch.awards & Channel.AWARD_GOLD) == 0 && ch.subs >= ChannelBalance.GOLD_SUBS) newBits |= Channel.AWARD_GOLD;
		if (newBits == 0) return;
		ch.awards |= newBits;
		for (ServerPlayer m : online) giveJoinAwards(m, ch);
		for (ServerPlayer m : online) update(m, "", true);
	}

	/** まだ受け取っていない再生ボタンを渡す（獲得の瞬間・ログイン時・合流時）。 */
	static void giveJoinAwards(ServerPlayer m, Channel ch) {
		int pending = ch.group.pendingAwards(m.getUUID(), ch.awards);
		if (pending == 0) return;
		ch.group.markGiven(m.getUUID(), pending);
		if ((pending & Channel.AWARD_SILVER) != 0) {
			giveStack(m, new ItemStack(ChannelRegistry.SILVER_PLAY_BUTTON));
			playSound(m, ChannelRegistry.SND_FANFARE, 1.0F);
			celebrate(m, "祝 チャンネル登録者10万人突破！", "銀の再生ボタンを獲得！", ChannelPayloads.Celebrate.SILVER);
		}
		if ((pending & Channel.AWARD_GOLD) != 0) {
			giveStack(m, new ItemStack(ChannelRegistry.GOLD_PLAY_BUTTON));
			playSound(m, ChannelRegistry.SND_FANFARE, 1.0F);
			celebrate(m, "祝 チャンネル登録者100万人突破！", "金の再生ボタンを獲得！", ChannelPayloads.Celebrate.GOLD);
		}
		ChannelData.get(m.level().getServer()).setDirty();
	}

	/** ログイン時: 名簿の名前を更新し、オフライン中に獲得した再生ボタンを渡す。 */
	static void onJoin(ServerPlayer p) {
		syncName(p);
		Channel ch = ChannelData.get(p.level().getServer()).of(p.getUUID());
		if (ch != null) giveJoinAwards(p, ch);
	}

	// ------------------------------------------------------------------ メンバー向けの共通処理

	static List<ServerPlayer> onlineMembers(MinecraftServer server, Channel ch) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ChannelRoster.Member m : ch.group.members) {
			ServerPlayer sp = server.getPlayerList().getPlayer(m.id);
			if (sp != null) out.add(sp);
		}
		return out;
	}

	static void telopAll(List<ServerPlayer> players, String text, int kind) {
		for (ServerPlayer m : players) telop(m, text, kind);
	}

	/** そのチャンネルの画面を開いているメンバー全員に最新の状態を送り直す（except は送信済みなので除く）。 */
	static void refreshViewers(MinecraftServer server, Channel ch, ServerPlayer except) {
		for (ServerPlayer m : onlineMembers(server, ch)) {
			if (m == except) continue;
			Session s = VIEWERS.get(m.getUUID());
			if (s != null) send(m, false, s, "", true);
		}
	}

	/** メンバー構成が変わった時: 関係者全員（参加・退出した人も）の画面を更新する。 */
	static void refreshMember(MinecraftServer server, ServerPlayer p) {
		Session s = VIEWERS.get(p.getUUID());
		if (s != null) send(p, false, s, "", true);
	}

	private static void celebrate(ServerPlayer p, String title, String sub, int kind) {
		ServerPlayNetworking.send(p, new ChannelPayloads.Celebrate(title, sub, kind));
	}

	// ------------------------------------------------------------------ 通知・効果音

	static void telop(ServerPlayer p, String text, int kind) {
		ServerPlayNetworking.send(p, new Telop(text, kind));
		if (kind == Telop.VIEWS || kind == Telop.SUBS || kind == Telop.TREND) playSound(p, ChannelRegistry.SND_COIN, 0.8F);
	}

	private static void playSound(ServerPlayer p, SoundEvent sound, float volume) {
		p.level().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, volume, 1.0F);
	}

	private static String shorten(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max) + "…";
	}

	// ------------------------------------------------------------------ 状態の掃除

	static void onDisconnect(ServerPlayer p) {
		VIEWERS.remove(p.getUUID());
	}

	static void onServerStopped() {
		VIEWERS.clear();
		HEADERS.clear();
	}

	// ------------------------------------------------------------------ デバッグコマンド用

	static String stats(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		Channel ch = ChannelData.get(server).ensure(p.getUUID(), p.getName().getString());
		StringBuilder sb = new StringBuilder();
		sb.append("登録者 ").append(ch.subs).append(" / 総再生 ").append(ch.totalViews).append(" / 所持金 ").append(ch.money)
			.append("円 / 炎上度 ").append(Math.round(ch.flame * 10) / 10.0).append(" / 動画 ").append(ch.videos.size()).append("本");
		for (int i = Math.max(0, ch.videos.size() - 3); i < ch.videos.size(); i++) {
			Video v = ch.videos.get(i);
			sb.append("\n  ・").append(v.title).append("  現在").append(v.views).append(" / 最終").append(v.finalViews)
				.append(" / 経過").append(v.age / 20).append("秒");
		}
		return sb.toString();
	}

	static void addMoney(ServerPlayer p, long amount) {
		ChannelData data = ChannelData.get(p.level().getServer());
		Channel ch = data.ensure(p.getUUID(), p.getName().getString());
		ch.money = Math.max(0, ch.money + amount);
		data.setDirty();
		update(p, "", true);
	}

	static void reset(ServerPlayer p) {
		ChannelData data = ChannelData.get(p.level().getServer());
		Channel ch = data.of(p.getUUID());
		if (ch != null) { ch.resetForBan(); data.setDirty(); refreshViewers(p.level().getServer(), ch, p); }
		update(p, "", true);
	}

	private ChannelService() {}
}
