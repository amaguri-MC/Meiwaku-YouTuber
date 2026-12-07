package dev.meiwaku.channel.client;

import dev.meiwaku.channel.logic.TitleGenerator;
import dev.meiwaku.channel.logic.VideoScoring;
import dev.meiwaku.channel.logic.ViewGrowth;
import dev.meiwaku.channel.net.ChannelPayloads;
import dev.meiwaku.channel.net.Snapshot;
import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.prank.PrankType;
import dev.meiwaku.core.replay.Recording;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * アップロードPC / スマホの画面。タブ: アップロード・チャンネル・ショップ（スマホはチャンネルだけ）。
 * 描画はすべて自前（バラエティ番組風の帯・極太縁取り文字）。バニラのウィジェットは入力欄だけ使う。
 */
final class ChannelScreen extends Screen {
	private static final int TAB_UPLOAD = 0, TAB_CHANNEL = 1, TAB_SHOP = 2;
	private static final int PAD = 6, ROW_CLIP = 24, ROW_VIDEO = 26, ROW_SHOP = 24, COMMENT_LINE = 10;

	private record Hit(int x, int y, int w, int h, Consumer<MouseButtonEvent> action) {}

	private Snapshot snap;
	private boolean pc;
	private int tab;

	// 手持ちクリップの選択
	private final Set<UUID> selected = new LinkedHashSet<>();
	private List<UUID> knownClips = new ArrayList<>();
	// チャンネル
	private UUID selVideo;
	private List<Snapshot.CommentLine> comments = List.of();
	private long lastCommentReq;
	// スクロール
	private int scrollClips, scrollVideos, scrollComments, scrollShop;
	// タイトル
	private EditBox titleBox;
	private String titleText = "";
	private String autoTitle = "";
	private boolean titleEdited;
	private int titleVariant;
	// メッセージ
	private String msg = "";
	private boolean msgOk = true;
	private long msgUntil;

	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, ItemStack> stacks = new HashMap<>();

	// レイアウト（フレームごとに計算）
	private int contY, contB, leftX, leftW, rightX, rightW;

	ChannelScreen(boolean pc, Snapshot snap) {
		super(Component.literal("チャンネル"));
		this.pc = pc;
		this.tab = pc ? TAB_UPLOAD : TAB_CHANNEL;
		apply(snap);
	}

	// ------------------------------------------------------------------ 状態の受け取り

	void update(boolean pc, Snapshot s) {
		this.pc = pc;
		if (!pc) tab = TAB_CHANNEL;
		apply(s);
	}

	private void apply(Snapshot s) {
		this.snap = s;
		List<UUID> ids = new ArrayList<>();
		for (Snapshot.ClipInfo c : s.clips()) ids.add(c.id());
		if (!ids.equals(knownClips)) {
			selected.retainAll(ids);
			for (UUID id : ids) if (!knownClips.contains(id)) selected.add(id);
			knownClips = ids;
			regenTitle(false);
		}
		boolean found = false;
		for (Snapshot.VideoInfo v : s.videos()) if (v.id().equals(selVideo)) found = true;
		if (!found) {
			selVideo = s.videos().isEmpty() ? null : s.videos().get(0).id();
			comments = List.of();
			lastCommentReq = 0;
		}
		if (!s.message().isEmpty()) {
			msg = s.message();
			msgOk = s.ok();
			msgUntil = System.currentTimeMillis() + 6000;
		}
	}

	void onComments(UUID video, List<Snapshot.CommentLine> lines) {
		if (video.equals(selVideo)) comments = lines;
	}

	// ------------------------------------------------------------------ 初期化

	@Override
	protected void init() {
		titleBox = new EditBox(font, 0, 0, 100, 12, Component.literal("タイトル"));
		titleBox.setBordered(false);
		titleBox.setMaxLength(60);
		titleBox.setValue(titleText);
		titleBox.setResponder(v -> {
			titleText = v;
			if (!v.equals(autoTitle)) titleEdited = true;
		});
		addWidget(titleBox);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void removed() {
		ClientPlayNetworking.send(new ChannelPayloads.Action(ChannelPayloads.OP_CLOSE, "", "", 0));
	}

	@Override
	public void tick() {
		long now = System.currentTimeMillis();
		if (tab == TAB_CHANNEL && selVideo != null && now - lastCommentReq > 2500) {
			lastCommentReq = now;
			send(ChannelPayloads.OP_COMMENTS, selVideo.toString(), "", 0);
		}
	}

	private static void send(int op, String a, String b, int n) {
		ClientPlayNetworking.send(new ChannelPayloads.Action(op, a, b, n));
	}

	private void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	// ------------------------------------------------------------------ タイトル・採点（クライアント側の見積り）

	private List<Recording.Header> selectedHeaders() {
		List<Recording.Header> out = new ArrayList<>();
		for (Snapshot.ClipInfo c : snap.clips()) {
			if (!selected.contains(c.id())) continue;
			List<Recording.PrankTag> tags = new ArrayList<>();
			for (Snapshot.TagInfo t : c.tags()) tags.add(new Recording.PrankTag(t.tick(), t.type(), 0, 0, 0, t.intensity(), t.onCamera(), t.detail()));
			out.add(new Recording.Header(c.id(), c.id(), "", "", 0L, c.duration(), c.selfie(), c.talk(), tags));
		}
		return out;
	}

	private void regenTitle(boolean force) {
		if (!force && titleEdited) return;
		List<Recording.Header> hs = selectedHeaders();
		if (hs.isEmpty()) {
			autoTitle = "";
		} else {
			List<VideoScoring.Tag> tags = VideoScoring.mergeTags(hs);
			int dur = Math.max(1, VideoScoring.totalDuration(hs));
			long talk = 0;
			for (Recording.Header h : hs) talk += h.talkTicks();
			autoTitle = TitleGenerator.generate(tags, tags.isEmpty() && talk / (double) dur > 0.3, titleVariant);
		}
		titleEdited = false;
		titleText = autoTitle;
		if (titleBox != null) titleBox.setValue(autoTitle);
		titleText = autoTitle;
		titleEdited = false;
	}

	/** 撮れ高の期待度 0..5（数字は出さずに星だけ見せる）。 */
	private int stars(VideoScoring.Result r) {
		double s = r.score();
		return s < 40 ? 0 : s < 150 ? 1 : s < 400 ? 2 : s < 900 ? 3 : s < 1800 ? 4 : 5;
	}

	// ------------------------------------------------------------------ 描画

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		hits.clear();
		Font f = font;
		int W = width, H = height;

		// 背景（濃い紫 + ストライプ）
		g.fill(0, 0, W, H, Ui.BG);
		for (int y = 0; y < H; y += 24) g.fill(0, y, W, y + 12, Ui.BG_STRIPE);

		drawHeader(g, f, mx, my, W);
		int statY = 26;
		drawStats(g, f, W, statY);
		int tabY = statY + 20;
		drawTabs(g, f, mx, my, W, tabY);

		contY = tabY + 20;
		contB = H - 22;
		leftX = PAD;
		leftW = (int) ((W - PAD * 3) * 0.54);
		rightX = leftX + leftW + PAD;
		rightW = W - PAD - rightX;

		if (titleBox != null) { titleBox.visible = false; titleBox.active = false; }
		switch (tab) {
			case TAB_UPLOAD -> drawUpload(g, f, mx, my);
			case TAB_CHANNEL -> drawChannel(g, f, mx, my);
			default -> drawShop(g, f, mx, my);
		}
		drawFooter(g, f, W, H);
	}

	private void drawHeader(GuiGraphicsExtractor g, Font f, int mx, int my, int W) {
		Ui.band(g, 0, 0, W, 24, Ui.RED);
		String title = snap.channelName().isEmpty() ? "チャンネル" : snap.channelName();
		Ui.outlinedScaled(g, f, title, 8, 6, Ui.YELLOW, 0xFF5A0F0C, 1.25F);
		String sub = pc ? "アップロードPC" : "スマホ";
		int sw = f.width(sub);
		// 再生ボタンの獲得状況（銀=10万人・金=100万人）
		int chipX = 8 + Ui.width(f, title, 1.25F) + 10;
		int chipRoom = W - 52 - 10 - sw - 8 - chipX;
		if (chipRoom >= 110) {
			int cwid = (chipRoom - 4) / 2;
			awardChip(g, f, chipX, 5, cwid, "銀", 100_000L, 1, 0xFFB8C4D8);
			awardChip(g, f, chipX + cwid + 4, 5, cwid, "金", 1_000_000L, 2, Ui.YELLOW);
		}
		button(g, f, mx, my, W - 52 - 4, 4, 52, 16, "とじる", Ui.BLUE, true, e -> onCloseClick());
		Ui.outlined(g, f, sub, W - 52 - 10 - sw, 8, Ui.WHITE, 0xFF5A0F0C);
	}

	/** 銀・金の再生ボタン。獲得済みなら色つき、まだなら暗くして「あと◯人」。 */
	private void awardChip(GuiGraphicsExtractor g, Font f, int x, int y, int w, String name, long need, int bit, int color) {
		boolean got = (snap.awards() & bit) != 0;
		int c = got ? color : 0xFF3A2A66;
		g.fill(x, y, x + w, y + 14, got ? Ui.WHITE : 0xFF8E1B18);
		g.fill(x + 1, y + 1, x + w - 1, y + 13, c);
		String t = got ? name + " 獲得済み" : name + " あと" + ViewGrowth.comma(Math.max(0, need - snap.subs())) + "人";
		Ui.outlined(g, f, Ui.ellipsize(f, t, w - 6), x + 3, y + 3, got ? Ui.BLACK : Ui.WHITE, got ? Ui.shade(c, 1.2F) : 0xFF14102A);
	}

	private void onCloseClick() { Minecraft.getInstance().gui.setScreen(null); }

	private int lastFlamePct = -1;
	private long recoverUntilMs;

	private void drawStats(GuiGraphicsExtractor g, Font f, int W, int y) {
		int gap = 4;
		int cw = (W - PAD * 2 - gap * 3) / 4;
		int x = PAD;
		chip(g, f, x, y, cw, "登録者", ViewGrowth.comma(snap.subs()) + "人", Ui.BLUE, Ui.WHITE);
		x += cw + gap;
		chip(g, f, x, y, cw, "総再生", ViewGrowth.comma(snap.totalViews()) + "回", Ui.GREEN, Ui.WHITE);
		x += cw + gap;
		chip(g, f, x, y, cw, "所持金", ViewGrowth.comma(snap.money()) + "円", Ui.YELLOW, Ui.BLACK);
		x += cw + gap;
		// 炎上度メーター
		int pct = Math.max(0, snap.flamePct());
		// 前回より下がっていたら「回復中↓」を数秒出す
		long nowMs = System.currentTimeMillis();
		if (lastFlamePct >= 0 && pct < lastFlamePct) recoverUntilMs = nowMs + 6000;
		lastFlamePct = pct;
		boolean recovering = nowMs < recoverUntilMs;
		boolean hot = pct >= 80;
		boolean blink = hot && (System.currentTimeMillis() / 250) % 2 == 0;
		int col = pct < 40 ? Ui.GREEN : pct < 70 ? Ui.ORANGE : Ui.RED;
		Ui.band(g, x, y, cw, 18, blink ? Ui.WHITE : Ui.BLACK);
		int bx = x + 3, by = y + 9, bw = cw - 6;
		g.fill(bx, by, bx + bw, by + 6, 0xFF3A3A3A);
		g.fill(bx, by, bx + Math.min(bw, bw * Math.min(100, pct) / 100), by + 6, col);
		String flameLabel = Ui.ellipsize(f, "炎上度 " + pct + "%" + (recovering ? " 回復中↓" : ""), cw - 6);
		Ui.outlined(g, f, flameLabel, x + 4, y + 1, blink ? Ui.RED : Ui.WHITE, blink ? Ui.WHITE : 0xFF3A0A0A);
	}

	private void chip(GuiGraphicsExtractor g, Font f, int x, int y, int w, String label, String value, int color, int text) {
		Ui.band(g, x, y, w, 18, color);
		int outline = Ui.shade(color, 0.3F);
		Ui.outlined(g, f, label, x + 4, y + 5, text, text == Ui.BLACK ? Ui.shade(color, 1.15F) : outline);
		String v = Ui.ellipsize(f, value, w - f.width(label) - 12);
		Ui.outlined(g, f, v, x + w - 4 - f.width(v), y + 5, text, text == Ui.BLACK ? Ui.shade(color, 1.15F) : outline);
	}

	private void drawTabs(GuiGraphicsExtractor g, Font f, int mx, int my, int W, int y) {
		String[] names = {"アップロード", "チャンネル", "ショップ"};
		int[] colors = {Ui.RED, Ui.BLUE, Ui.GREEN};
		int tw = Math.min(96, (W - PAD * 2 - 8) / 3);
		int x = PAD;
		for (int i = 0; i < 3; i++) {
			if (!pc && i != TAB_CHANNEL) continue;
			boolean sel = tab == i;
			int c = sel ? colors[i] : Ui.shade(colors[i], 0.55F);
			int h = sel ? 18 : 15;
			int yy = y + (sel ? 0 : 3);
			g.fill(x - 1, yy - 1, x + tw + 1, yy + h + (sel ? 2 : 0), sel ? Ui.WHITE : Ui.shade(colors[i], 0.35F));
			g.fill(x, yy, x + tw, yy + h + (sel ? 1 : 0), c);
			if (sel) g.fill(x, yy + h - 2, x + tw, yy + h + 1, Ui.YELLOW);
			Ui.outlinedCentered(g, f, names[i], x + tw / 2, yy + 4, Ui.WHITE, Ui.shade(colors[i], 0.3F), 1.0F);
			final int idx = i;
			hit(x, yy, tw, h, null, e -> { if (tab != idx) { tab = idx; lastCommentReq = 0; } });
			x += tw + 4;
		}
	}

	private void drawFooter(GuiGraphicsExtractor g, Font f, int W, int H) {
		int y = H - 20;
		boolean show = System.currentTimeMillis() < msgUntil && !msg.isEmpty();
		int color = show ? (msgOk ? Ui.GREEN : Ui.RED) : Ui.shade(Ui.BLUE, 0.7F);
		Ui.band(g, 0, y, W, 20, color);
		String text = show ? msg : hint();
		Ui.outlined(g, f, Ui.ellipsize(f, text, W - 16), 8, y + 6, Ui.WHITE, Ui.shade(color, 0.3F));
	}

	private String hint() {
		return switch (tab) {
			case TAB_UPLOAD -> "撮ったクリップを選んで、タイトルをつけてアップロード！";
			case TAB_CHANNEL -> "再生数は約6分かけて伸びていくよ（↑は伸びている途中）";
			default -> "お金で道具を買おう（クリックで1個 / Shiftクリックで5個）";
		};
	}

	// ------------------------------------------------------------------ アップロード

	private void drawUpload(GuiGraphicsExtractor g, Font f, int mx, int my) {
		// 左: クリップ一覧
		Ui.band(g, leftX, contY, leftW, 14, Ui.RED);
		Ui.outlined(g, f, "撮ったクリップ（SDカード）", leftX + 5, contY + 3, Ui.WHITE, 0xFF5A0F0C);
		int listY = contY + 16, listB = contB;
		int listH = listB - listY;
		Ui.panel(g, leftX, listY, leftW, listH, 0xFF1B0F3A);
		List<Snapshot.ClipInfo> clips = snap.clips();
		int total = clips.size() * ROW_CLIP;
		scrollClips = Math.max(0, Math.min(scrollClips, Math.max(0, total - (listH - 6))));
		g.enableScissor(leftX + 3, listY + 3, leftX + leftW - 3, listB - 3);
		if (clips.isEmpty()) {
			Ui.outlined(g, f, "SDカードを持ってね", leftX + 10, listY + 10, Ui.GREY, Ui.BLACK);
			Ui.outlined(g, f, "（録画は撮影機材で）", leftX + 10, listY + 22, Ui.GREY, Ui.BLACK);
		}
		for (int i = 0; i < clips.size(); i++) {
			Snapshot.ClipInfo c = clips.get(i);
			int ry = listY + 4 + i * ROW_CLIP - scrollClips;
			if (ry + ROW_CLIP < listY || ry > listB) continue;
			boolean on = selected.contains(c.id());
			g.fill(leftX + 4, ry, leftX + leftW - 4, ry + ROW_CLIP - 2, on ? 0xFF3B2A7A : 0xFF261750);
			// チェック
			g.fill(leftX + 7, ry + 6, leftX + 19, ry + 18, Ui.WHITE);
			g.fill(leftX + 8, ry + 7, leftX + 18, ry + 17, on ? Ui.YELLOW : Ui.BLACK);
			if (on) g.fill(leftX + 11, ry + 10, leftX + 15, ry + 14, Ui.RED);
			int tags = 0;
			for (Snapshot.TagInfo t : c.tags()) if (t.onCamera()) tags++;
			Ui.outlined(g, f, "カード" + c.card() + "  " + Ui.time(c.duration()), leftX + 24, ry + 3, Ui.WHITE, Ui.BLACK);
			Ui.outlined(g, f, "撮れ高 " + tags + "個" + (c.talk() > 0 ? "  トーク有" : ""), leftX + 24, ry + 13, tags > 0 ? Ui.YELLOW : Ui.GREY, Ui.BLACK);
			final UUID id = c.id();
			hit(leftX + 4, ry, leftW - 4 - 52, ROW_CLIP - 2, new int[] {listY, listB}, e -> {
				if (!selected.remove(id)) selected.add(id);
				regenTitle(false);
			});
			int bx = leftX + leftW - 4 - 48;
			boolean clipped = ry + 3 < listY || ry + ROW_CLIP - 5 > listB;
			button(g, f, mx, my, bx, ry + 3, 46, 16, "確認再生", Ui.BLUE, !clipped, e -> {
				send(ChannelPayloads.OP_PREVIEW, id.toString(), "", 0);
				onCloseClick();
			});
		}
		g.disableScissor();

		// 右: タイトル・見積り・アップロード
		boolean banned = snap.banSeconds() > 0;
		Ui.band(g, rightX, contY, rightW, 14, Ui.PINK);
		Ui.outlined(g, f, "動画タイトル", rightX + 5, contY + 3, Ui.WHITE, 0xFF5A1038);
		int ty = contY + 16;
		Ui.panel(g, rightX, ty, rightW, 18, Ui.WHITE);
		if (titleBox != null) {
			titleBox.setX(rightX + 5);
			titleBox.setY(ty + 5);
			titleBox.setWidth(rightW - 10);
			titleBox.setHeight(10);
			titleBox.setTextColor(0xFF141414);
			titleBox.visible = !banned;
			titleBox.active = !banned;
			titleBox.extractRenderState(g, mx, my, 0.0F);
		}
		button(g, f, mx, my, rightX, ty + 21, 74, 15, "タイトル再生成", Ui.ORANGE, !banned && !selected.isEmpty(), e -> {
			titleVariant++;
			regenTitle(true);
		});

		List<Recording.Header> hs = selectedHeaders();
		VideoScoring.Result r = VideoScoring.score(new VideoScoring.Input(hs, snap.subs(), Map.of(), 0L, 0.0));
		int sy = ty + 40;
		Ui.outlined(g, f, "撮れ高予想", rightX + 2, sy, Ui.WHITE, Ui.BLACK);
		int st = hs.isEmpty() ? 0 : stars(r);
		for (int i = 0; i < 5; i++) {
			int sx = rightX + 60 + i * 13;
			g.fill(sx, sy - 1, sx + 11, sy + 10, Ui.WHITE);
			g.fill(sx + 1, sy, sx + 10, sy + 9, i < st ? Ui.YELLOW : 0xFF3A2A66);
		}
		// ネタの内訳（映ったもの）
		Map<PrankType, Integer> counts = new java.util.EnumMap<>(PrankType.class);
		for (VideoScoring.Tag t : VideoScoring.mergeTags(hs)) if (t.onCamera()) counts.merge(t.type(), 1, Integer::sum);
		List<Map.Entry<PrankType, Integer>> es = new ArrayList<>(counts.entrySet());
		es.sort((a, b) -> Integer.compare(b.getKey().score * b.getValue(), a.getKey().score * a.getValue()));
		int ny = sy + 14;
		for (int i = 0; i < Math.min(3, es.size()); i++) {
			String line = es.get(i).getKey().label + " ×" + es.get(i).getValue();
			Ui.outlined(g, f, Ui.ellipsize(f, line, rightW - 8), rightX + 4, ny, Ui.YELLOW, Ui.BLACK);
			ny += 10;
		}
		if (es.isEmpty()) Ui.outlined(g, f, hs.isEmpty() ? "クリップを選んでね" : "映ったネタがない…", rightX + 4, ny, Ui.GREY, Ui.BLACK);

		// アップロードボタン
		int bh = 24, by = contB - bh;
		boolean can = !banned && !hs.isEmpty();
		button(g, f, mx, my, rightX, by, rightW, bh, can ? "アップロード！" : "アップロードできない", Ui.RED, can, e -> {
			StringBuilder csv = new StringBuilder();
			for (Snapshot.ClipInfo c : snap.clips()) {
				if (!selected.contains(c.id())) continue;
				if (csv.length() > 0) csv.append(',');
				csv.append(c.id());
			}
			send(ChannelPayloads.OP_UPLOAD, titleText, csv.toString(), 0);
		});

		if (banned) drawBan(g, f, rightX, contY + 16, rightW, by - contY - 20);
	}

	/** BAN の画面（ギャグ演出: 黄黒の注意帯 + 点滅）。 */
	private void drawBan(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h) {
		boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
		g.fill(x, y, x + w, y + h, 0xFF000000);
		int stripe = 8;
		long shift = (System.currentTimeMillis() / 60) % (stripe * 2);
		for (int i = 0; i < 2; i++) {
			int yy = i == 0 ? y : y + h - 8;
			for (int xx = (int) -shift; xx < w; xx += stripe * 2) {
				int x0 = Math.max(0, xx), x1 = Math.min(w, xx + stripe);
				if (x1 > x0) g.fill(x + x0, yy, x + x1, yy + 8, Ui.YELLOW);
			}
		}
		Ui.outlinedCentered(g, f, "チャンネル停止中！", x + w / 2, y + 14, blink ? Ui.RED : Ui.WHITE, Ui.BLACK, 1.3F);
		Ui.outlinedCentered(g, f, "炎上しすぎました…", x + w / 2, y + 30, Ui.WHITE, Ui.BLACK, 1.0F);
		int s = snap.banSeconds();
		Ui.outlinedCentered(g, f, "解除まで " + (s / 60) + ":" + String.format("%02d", s % 60), x + w / 2, y + 44, Ui.YELLOW, Ui.BLACK, 1.0F);
		if (h > 64) Ui.outlinedCentered(g, f, "3分間、反省しよう", x + w / 2, y + 58, Ui.GREY, Ui.BLACK, 1.0F);
	}

	// ------------------------------------------------------------------ チャンネル

	/** チャンネルタブの右側をメンバー一覧にするか。 */
	private boolean showMembers;

	private void drawChannel(GuiGraphicsExtractor g, Font f, int mx, int my) {
		Ui.band(g, leftX, contY, leftW, 14, Ui.BLUE);
		Ui.outlined(g, f, "投稿した動画（" + snap.videos().size() + "本）", leftX + 5, contY + 3, Ui.WHITE, 0xFF0B1F55);
		int mbw = f.width("メンバー(" + snap.members().size() + ")") + 10;
		button(g, f, mx, my, leftX + leftW - mbw - 2, contY + 1, mbw, 12, "メンバー(" + snap.members().size() + ")", showMembers ? Ui.YELLOW : Ui.ORANGE, true, e -> showMembers = !showMembers);
		int listY = contY + 16, listB = contB, listH = listB - listY;
		Ui.panel(g, leftX, listY, leftW, listH, 0xFF1B0F3A);
		List<Snapshot.VideoInfo> vs = snap.videos();
		int total = vs.size() * ROW_VIDEO;
		scrollVideos = Math.max(0, Math.min(scrollVideos, Math.max(0, total - (listH - 6))));
		g.enableScissor(leftX + 3, listY + 3, leftX + leftW - 3, listB - 3);
		if (vs.isEmpty()) Ui.outlined(g, f, "まだ動画がありません", leftX + 10, listY + 10, Ui.GREY, Ui.BLACK);
		for (int i = 0; i < vs.size(); i++) {
			Snapshot.VideoInfo v = vs.get(i);
			int ry = listY + 4 + i * ROW_VIDEO - scrollVideos;
			if (ry + ROW_VIDEO < listY || ry > listB) continue;
			boolean sel = v.id().equals(selVideo);
			g.fill(leftX + 4, ry, leftX + leftW - 4, ry + ROW_VIDEO - 2, sel ? 0xFF2F5BD0 : 0xFF261750);
			if (sel) g.fill(leftX + 4, ry, leftX + 7, ry + ROW_VIDEO - 2, Ui.YELLOW);
			Ui.outlined(g, f, Ui.ellipsize(f, v.title(), leftW - 20), leftX + 10, ry + 3, Ui.WHITE, Ui.BLACK);
			int x = leftX + 10;
			String views = ViewGrowth.comma(v.views()) + "回";
			Ui.outlined(g, f, views, x, ry + 14, Ui.YELLOW, Ui.BLACK);
			x += f.width(views) + 3;
			if (v.growing()) { Ui.arrowUp(g, x, ry + 14, Ui.GREEN); x += 10; }
			if (v.trending()) {
				g.fill(x, ry + 13, x + f.width("急上昇") + 4, ry + 23, Ui.PINK);
				Ui.outlined(g, f, "急上昇", x + 2, ry + 14, Ui.WHITE, 0xFF5A1038);
				x += f.width("急上昇") + 7;
			}
			String likes = "高評価 " + ViewGrowth.comma(v.likes());
			if (x + f.width(likes) < leftX + leftW - 8) Ui.outlined(g, f, likes, x, ry + 14, Ui.WHITE, Ui.BLACK);
			if (!v.uploader().isEmpty()) {
				String by = "投稿: " + v.uploader();
				int bw0 = f.width(by);
				if (leftX + leftW - 10 - bw0 > leftX + 12 + f.width(title0(v.title(), f, leftW))) Ui.outlined(g, f, by, leftX + leftW - 10 - bw0, ry + 3, 0xFF9AD0FF, Ui.BLACK);
			}
			final UUID id = v.id();
			hit(leftX + 4, ry, leftW - 8, ROW_VIDEO - 2, new int[] {listY, listB}, e -> {
				selVideo = id;
				comments = List.of();
				scrollComments = 0;
				lastCommentReq = 0;
			});
		}
		g.disableScissor();

		if (showMembers) { drawMembers(g, f, mx, my); return; }
		// 右: 詳細
		Ui.band(g, rightX, contY, rightW, 14, Ui.GREEN);
		Ui.outlined(g, f, "動画の詳細", rightX + 5, contY + 3, Ui.WHITE, 0xFF0A3A1A);
		Snapshot.VideoInfo sel = null;
		for (Snapshot.VideoInfo v : vs) if (v.id().equals(selVideo)) sel = v;
		int dy = contY + 18;
		if (sel == null) {
			Ui.outlined(g, f, "動画を選んでね", rightX + 6, dy + 4, Ui.GREY, Ui.BLACK);
			return;
		}
		String t1 = f.plainSubstrByWidth(sel.title(), rightW - 8);
		Ui.outlined(g, f, t1, rightX + 4, dy, Ui.WHITE, Ui.BLACK);
		String rest = sel.title().substring(t1.length());
		if (!rest.isEmpty()) Ui.outlined(g, f, Ui.ellipsize(f, rest, rightW - 8), rightX + 4, dy + 10, Ui.WHITE, Ui.BLACK);
		dy += 22;
		String big = ViewGrowth.comma(sel.views()) + " 回再生";
		Ui.outlinedScaled(g, f, big, rightX + 4, dy, Ui.YELLOW, Ui.BLACK, 1.3F);
		if (sel.growing()) Ui.arrowUp(g, rightX + 8 + Ui.width(f, big, 1.3F), dy + 2, Ui.GREEN);
		dy += 15;
		if (!sel.uploader().isEmpty()) { Ui.outlined(g, f, "投稿者: " + sel.uploader(), rightX + 4, dy, 0xFF9AD0FF, Ui.BLACK); dy += 11; }
		Ui.outlined(g, f, "高評価 " + ViewGrowth.comma(sel.likes()) + "（" + sel.goodPct() + "%）  " + Ui.ago(sel.ageSeconds()),
			rightX + 4, dy, Ui.WHITE, Ui.BLACK);
		dy += 13;
		final UUID vid = sel.id();
		button(g, f, mx, my, rightX, dy, rightW, 18, "この動画を視聴する", Ui.GREEN, true, e -> {
			send(ChannelPayloads.OP_WATCH, vid.toString(), "", 0);
			onCloseClick();
		});
		dy += 22;
		Ui.outlined(g, f, "コメント（" + sel.comments() + "件）", rightX + 4, dy, Ui.PINK, Ui.BLACK);
		dy += 11;
		int cb = contB;
		int ch = cb - dy;
		if (ch < 12) return;
		Ui.panel(g, rightX, dy, rightW, ch, 0xFF1B0F3A);
		int lines = comments.size() * 2;
		int tot = lines * COMMENT_LINE;
		scrollComments = Math.max(0, Math.min(scrollComments, Math.max(0, tot - (ch - 6))));
		g.enableScissor(rightX + 3, dy + 3, rightX + rightW - 3, cb - 3);
		if (comments.isEmpty()) Ui.outlined(g, f, "まだコメントがありません", rightX + 6, dy + 5, Ui.GREY, Ui.BLACK);
		for (int i = 0; i < comments.size(); i++) {
			Snapshot.CommentLine c = comments.get(i);
			int cy = dy + 4 + i * COMMENT_LINE * 2 - scrollComments;
			if (cy + COMMENT_LINE * 2 < dy || cy > cb) continue;
			g.text(f, Ui.ellipsize(f, c.name(), rightW - 12), rightX + 6, cy, 0xFF9AA5C8, false);
			g.text(f, Ui.ellipsize(f, c.text(), rightW - 18), rightX + 12, cy + COMMENT_LINE, 0xFF000000 | c.color(), false);
		}
		g.disableScissor();
	}

	private static String title0(String t, Font f, int leftW) { return Ui.ellipsize(f, t, leftW - 20); }

	/** メンバー一覧と、近くのプレイヤーの招待ボタン。 */
	private void drawMembers(GuiGraphicsExtractor g, Font f, int mx, int my) {
		Ui.band(g, rightX, contY, rightW, 14, Ui.ORANGE);
		Ui.outlined(g, f, "メンバー（" + snap.members().size() + "人）", rightX + 5, contY + 3, Ui.WHITE, 0xFF5A2A00);
		int y = contY + 18;
		if (!snap.hasChannel()) {
			Ui.outlined(g, f, "まだチャンネルがありません", rightX + 4, y, Ui.GREY, Ui.BLACK);
			Ui.outlined(g, f, "/meiwaku channel create <名前>", rightX + 4, y + 11, Ui.WHITE, Ui.BLACK);
			Ui.outlined(g, f, "か /meiwaku start で作れます", rightX + 4, y + 22, Ui.WHITE, Ui.BLACK);
			return;
		}
		for (Snapshot.MemberInfo m : snap.members()) {
			if (y + 10 > contB - 40) break;
			g.fill(rightX + 4, y + 2, rightX + 8, y + 6, m.online() ? Ui.GREEN : 0xFF555555);
			Ui.outlined(g, f, Ui.ellipsize(f, (m.owner() ? "★ " : "") + m.name() + (m.online() ? "" : "（オフライン）"), rightW - 18), rightX + 12, y, Ui.WHITE, Ui.BLACK);
			y += 11;
		}
		y += 4;
		Ui.outlined(g, f, "近くのプレイヤーを招待", rightX + 4, y, Ui.YELLOW, Ui.BLACK);
		y += 12;
		if (snap.nearby().isEmpty()) {
			Ui.outlined(g, f, "近くに招待できる人がいません", rightX + 6, y, Ui.GREY, Ui.BLACK);
			Ui.outlined(g, f, "（/meiwaku channel invite でも招待できます）", rightX + 6, y + 11, Ui.GREY, Ui.BLACK);
			return;
		}
		for (String n : snap.nearby()) {
			if (y + 16 > contB) break;
			final String name = n;
			Ui.outlined(g, f, Ui.ellipsize(f, n, rightW - 70), rightX + 6, y + 4, Ui.WHITE, Ui.BLACK);
			button(g, f, mx, my, rightX + rightW - 60, y, 56, 15, "招待", Ui.GREEN, true, e -> send(ChannelPayloads.OP_INVITE, name, "", 0));
			y += 17;
		}
	}

	// ------------------------------------------------------------------ ショップ

	private ItemStack stack(String id) {
		return stacks.computeIfAbsent(id, k -> {
			Item item = BuiltInRegistries.ITEM.getValue(Meiwaku.id(k));
			return item == null ? ItemStack.EMPTY : new ItemStack(item);
		});
	}

	private void drawShop(GuiGraphicsExtractor g, Font f, int mx, int my) {
		int x = PAD, w = width - PAD * 2;
		Ui.band(g, x, contY, w, 14, Ui.GREEN);
		Ui.outlined(g, f, "ショップ（所持金 " + ViewGrowth.comma(snap.money()) + "円）", x + 5, contY + 3, Ui.WHITE, 0xFF0A3A1A);
		int listY = contY + 16, listB = contB, listH = listB - listY;
		Ui.panel(g, x, listY, w, listH, 0xFF1B0F3A);
		List<Snapshot.ShopInfo> items = snap.shop();
		int total = items.size() * ROW_SHOP;
		scrollShop = Math.max(0, Math.min(scrollShop, Math.max(0, total - (listH - 6))));
		g.enableScissor(x + 3, listY + 3, x + w - 3, listB - 3);
		if (items.isEmpty()) Ui.outlined(g, f, "いまは何も売っていません", x + 10, listY + 10, Ui.GREY, Ui.BLACK);
		for (int i = 0; i < items.size(); i++) {
			Snapshot.ShopInfo it = items.get(i);
			int ry = listY + 4 + i * ROW_SHOP - scrollShop;
			if (ry + ROW_SHOP < listY || ry > listB) continue;
			boolean afford = snap.money() >= it.price();
			g.fill(x + 4, ry, x + w - 4, ry + ROW_SHOP - 2, i % 2 == 0 ? 0xFF261750 : 0xFF2E1D5E);
			g.fill(x + 6, ry + 2, x + 6 + 20, ry + 2 + 20, 0xFF120A2A);
			ItemStack st = stack(it.id());
			if (!st.isEmpty()) {
				g.fakeItem(st, x + 8, ry + 4);
				Ui.outlined(g, f, st.getHoverName().getString(), x + 32, ry + 8, Ui.WHITE, Ui.BLACK);
			} else {
				Ui.outlined(g, f, it.id(), x + 32, ry + 8, Ui.WHITE, Ui.BLACK);
			}
			String price = ViewGrowth.comma(it.price()) + "円";
			int bw = 46;
			int bx = x + w - 4 - bw - 2;
			Ui.outlined(g, f, price, bx - 6 - f.width(price), ry + 8, afford ? Ui.YELLOW : Ui.RED, Ui.BLACK);
			final String id = it.id();
			boolean clipped = ry + 3 < listY || ry + ROW_SHOP - 5 > listB;
			button(g, f, mx, my, bx, ry + 3, bw, 16, "買う", Ui.ORANGE, afford && !clipped, e -> send(ChannelPayloads.OP_BUY, id, "", e.hasShiftDown() ? 5 : 1));
		}
		g.disableScissor();
	}

	// ------------------------------------------------------------------ 入力

	/** 自作ボタン: 描画して、押せるなら当たり判定を登録。 */
	private void button(GuiGraphicsExtractor g, Font f, int mx, int my, int x, int y, int w, int h, String label, int color,
			boolean enabled, Consumer<MouseButtonEvent> action) {
		boolean hover = enabled && mx >= x && mx < x + w && my >= y && my < y + h;
		Ui.button(g, f, x, y, w, h, label, color, hover, enabled);
		if (enabled) hit(x, y, w, h, null, action);
	}

	/** clip = {上, 下}（スクロール領域）。領域の外にはみ出した部分は押せない。 */
	private void hit(int x, int y, int w, int h, int[] clip, Consumer<MouseButtonEvent> action) {
		int y0 = y, y1 = y + h;
		if (clip != null) { y0 = Math.max(y0, clip[0]); y1 = Math.min(y1, clip[1]); }
		if (y1 > y0) hits.add(new Hit(x, y0, w, y1 - y0, action));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit h = hits.get(i);
				if (event.x() >= h.x() && event.x() < h.x() + h.w() && event.y() >= h.y() && event.y() < h.y() + h.h()) {
					click();
					h.action().accept(event);
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int d = (int) Math.round(-sy * 14);
		if (tab == TAB_UPLOAD && mx < rightX) scrollClips += d;
		else if (tab == TAB_CHANNEL && mx < rightX) scrollVideos += d;
		else if (tab == TAB_CHANNEL) scrollComments += d;
		else if (tab == TAB_SHOP) scrollShop += d;
		return true;
	}
}
