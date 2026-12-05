package dev.meiwaku.replay.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meiwaku.core.npc.NpcSpeech;
import dev.meiwaku.core.replay.Recording;
import dev.meiwaku.replay.CommentLanes;
import dev.meiwaku.replay.PlaybackTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * 視聴画面（YouTube / ニコ動風オーバーレイ）。入力を取るだけの自作 Screen で、ゲームは止めない。
 * 上下に黒帯、下にシークバー、左上にタイトルと再生数、右上に再生状態、コメントが右から左へ流れる。
 * Space = 一時停止、→ = 2倍速トグル、ESC = 終了。
 */
public final class ReplayScreen extends Screen {
	private static final int COMMENT_CROSS_TICKS = 140;
	private static final int RED = 0xE60012;
	private static final int YELLOW = 0xFFE600;

	// コメントの段割り当てのキャッシュ（画面サイズが変わったら作り直す）
	private int layoutKey = -1;
	private int[] lanes = new int[0];
	private int[] widths = new int[0];
	private int laneH = 14;
	private float commentScale = 1.5f;

	public ReplayScreen() {
		super(Component.translatable("meiwaku.replay.screen"));
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public boolean shouldCloseOnEsc() { return false; }

	/** 背景（暗転・ぼかし）は描かない。ワールドをそのまま見せる。 */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_ESCAPE) {
			ReplayPlayer.requestExit(Minecraft.getInstance());
			return true;
		}
		if (key == InputConstants.KEY_SPACE) {
			ReplayPlayer.togglePause();
			return true;
		}
		if (key == InputConstants.KEY_RIGHT) {
			ReplayPlayer.toggleSpeed();
			return true;
		}
		return false;
	}

	private static String tr(String key, Object... args) {
		return Component.translatable("meiwaku.replay." + key, args).getString();
	}

	// ================= 描画 =================

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		ReplayPlayer.Session s = ReplayPlayer.current();
		if (s == null) return;
		Font f = Minecraft.getInstance().font;
		int w = g.guiWidth(), h = g.guiHeight();

		switch (s.phase) {
			case RECEIVING, DECODING -> {
				g.fill(0, 0, w, h, 0xFF000000);
				long got = 0, all = 0;
				for (int i = 0; i < s.buffers.length; i++) { got += s.filled[i]; all += s.buffers[i].length; }
				int pct = all <= 0 ? 0 : (int) Math.min(100, got * 100 / all);
				centered(g, f, tr("loading") + (s.phase == ReplayPlayer.Phase.RECEIVING ? " " + pct + "%" : ""), w / 2f, h / 2f - 8, 2f, 0xFFFFFF, RED, 1);
				return;
			}
			case LOADING -> {
				boolean later = s.timeline != null && s.timeline.clip() > 0;
				g.fill(0, 0, w, h, later ? 0xFFFFFFFF : 0xFF000000);
				centered(g, f, tr("loading"), w / 2f, h / 2f - 8, 2f, later ? RED : 0xFFFFFF, later ? 0xFFFFFF : RED, 1);
				return;
			}
			default -> {}
		}

		PlaybackTimeline tl = s.timeline;
		boolean playing = s.phase == ReplayPlayer.Phase.PLAYING;
		int topH = Math.max(32, h / 9);
		int botH = Math.max(38, h / 7);
		double interp = playing && !tl.paused() ? partialTick * tl.speed() : 0;
		double tClip = Math.min(tl.clipLength(tl.clip()), tl.time() + interp);
		double now = tl.clipStart(tl.clip()) + tClip;

		drawComments(g, f, s, now, w, topH, h - botH);
		drawChat(g, f, tl.recording(), tClip, w, h - botH);
		drawSpeech(g, f, s, tl.recording(), tClip, w, topH, h - botH);
		if (playing && s.lastCamera != null && s.lastCamera.selfie()) drawSelfieBadge(g, f, topH);

		// 黒帯
		g.fill(0, 0, w, topH, 0xFF000000);
		g.fill(0, h - botH, w, h, 0xFF000000);
		drawTop(g, f, s, w, topH);
		drawBottom(g, f, s, now, w, h, botH);

		if (playing && s.flash > 0) {
			int a = Math.max(0, Math.min(255, 255 * s.flash / ReplayPlayer.FLASH_TICKS));
			g.fill(0, 0, w, h, (a << 24) | 0xFFFFFF);
		}
		if (s.phase == ReplayPlayer.Phase.ENDING) drawEndCard(g, f, s, partialTick, w, h);
	}

	private void drawTop(GuiGraphicsExtractor g, Font f, ReplayPlayer.Session s, int w, int topH) {
		outlined(g, f, s.title, 8, 4, 1.4f, 0xFFFFFF, RED, 2);
		if (s.views >= 0) outlined(g, f, tr("views", String.format("%,d", s.views)), 8, 4 + 9 * 1.4f + 5, 1.0f, 0xFFFFFF, 0x000000, 1);

		PlaybackTimeline tl = s.timeline;
		String label;
		int bg;
		if (s.phase == ReplayPlayer.Phase.ENDING) { label = tr("end_label"); bg = 0xFF7C4DFF; }
		else if (tl.paused()) { label = tr("paused"); bg = 0xFFFF9800; }
		else if (tl.speed() >= 2) { label = tr("fast"); bg = 0xFF2979FF; }
		else { label = tr("playing"); bg = 0xFFE60012; }
		int tw = f.width(label);
		int bx = w - tw - 22, by = 5, bh = Math.max(16, topH - 10);
		g.fill(bx - 2, by - 2, w - 6, by + bh + 2, 0xFFFFFFFF);
		g.fill(bx, by, w - 8, by + bh, bg);
		g.text(f, label, bx + 6, by + (bh - 8) / 2, 0xFFFFFFFF, true);
	}

	private void drawBottom(GuiGraphicsExtractor g, Font f, ReplayPlayer.Session s, double now, int w, int h, int botH) {
		PlaybackTimeline tl = s.timeline;
		int total = Math.max(1, tl.totalTicks());
		int bx = 10, bw = w - 20, by = h - botH + 10, bh = 5;
		double frac = Math.max(0, Math.min(1, now / total));

		g.fill(bx, by, bx + bw, by + bh, 0xFF606060);
		g.fill(bx, by, bx + (int) (bw * frac), by + bh, 0xFFFF2D2D);
		// 自撮り区間の印
		for (int i = 0; i < tl.clipCount() && i < s.selfieRanges.size(); i++) {
			int start = tl.clipStart(i);
			for (int[] rg : s.selfieRanges.get(i)) {
				int x1 = bx + (int) (bw * (start + rg[0]) / (double) total);
				int x2 = Math.max(x1 + 2, bx + (int) (bw * (start + rg[1]) / (double) total));
				g.fill(x1, by - 4, x2, by, 0xFFFF4FD8);
			}
		}
		// クリップの境目
		for (int i = 1; i < tl.clipCount(); i++) {
			int x = bx + (int) (bw * tl.clipStart(i) / (double) total);
			g.fill(x, by - 1, x + 2, by + bh + 1, 0xFFFFFFFF);
		}
		// つまみ
		int kx = bx + (int) (bw * frac);
		g.fill(kx - 5, by - 4, kx + 5, by + bh + 4, 0xFFFFFFFF);
		g.fill(kx - 3, by - 2, kx + 3, by + bh + 2, 0xFFFF2D2D);

		String time = PlaybackTimeline.formatTime(now) + " / " + PlaybackTimeline.formatTime(total);
		if (tl.clipCount() > 1) time += "   " + tr("clip", tl.clip() + 1, tl.clipCount());
		outlined(g, f, time, bx, by + 14, 1.0f, 0xFFFFFF, 0x000000, 1);
		String hint = tr("hint");
		g.text(f, hint, w - 10 - f.width(hint), by + 15, 0xFFCCCCCC, true);
	}

	private void drawSelfieBadge(GuiGraphicsExtractor g, Font f, int topH) {
		String t = tr("selfie");
		float sc = 1.3f;
		int bw = (int) (f.width(t) * sc) + 16;
		g.fill(0, topH + 6, bw, topH + 6 + 22, 0xFF8A0F6E);
		g.fill(0, topH + 8, bw - 2, topH + 6 + 20, 0xFFFF4FD8);
		outlined(g, f, t, 8, topH + 6 + 7, sc, 0xFFFFFF, 0x8A0F6E, 1);
	}

	// ================= コメント・チャット =================

	private void layoutComments(ReplayPlayer.Session s, Font f, int w, int areaTop, int areaBottom) {
		int h = areaBottom - areaTop;
		int key = w * 7919 + h;
		if (key == layoutKey && widths.length == s.commentTicks.length) return;
		layoutKey = key;
		commentScale = Math.max(1.2f, Math.min(2.2f, (areaBottom + 60) / 170f));
		laneH = (int) (9 * commentScale) + 4;
		int laneCount = Math.max(1, Math.min(16, (h - 8) / laneH));
		widths = new int[s.commentTicks.length];
		for (int i = 0; i < widths.length; i++) widths[i] = (int) (f.width(s.commentTexts[i]) * commentScale) + 4;
		lanes = CommentLanes.assign(s.commentTicks, widths, laneCount, w, COMMENT_CROSS_TICKS, 24);
	}

	private void drawComments(GuiGraphicsExtractor g, Font f, ReplayPlayer.Session s, double now, int w, int areaTop, int areaBottom) {
		if (s.commentTicks.length == 0) return;
		layoutComments(s, f, w, areaTop, areaBottom);
		for (int i = 0; i < s.commentTicks.length; i++) {
			int tick = s.commentTicks[i];
			if (now < tick || now > tick + CommentLanes.lifeTicks(widths[i], w, COMMENT_CROSS_TICKS)) continue;
			double x = CommentLanes.x(tick, now, w, COMMENT_CROSS_TICKS);
			float y = areaTop + 4 + lanes[i] * laneH;
			outlined(g, f, s.commentTexts[i], (float) x, y, commentScale, s.commentColors[i] & 0xFFFFFF, 0x000000, 1);
		}
	}

	private void drawChat(GuiGraphicsExtractor g, Font f, Recording r, double tClip, int w, int areaBottom) {
		if (r.chat.isEmpty()) return;
		int shown = 0;
		for (int i = r.chat.size() - 1; i >= 0 && shown < 3; i--) {
			Recording.ChatLine c = r.chat.get(i);
			if (c.name().startsWith(NpcSpeech.PREFIX)) continue;
			if (c.tick() > tClip || tClip >= c.tick() + 100) continue;
			String text = c.name().isEmpty() ? c.text() : c.name() + ": " + c.text();
			float sc = 1.3f;
			float x = (w - f.width(text) * sc) / 2f;
			float y = areaBottom - 6 - 9 * sc - shown * (9 * sc + 5);
			outlined(g, f, text, x, y, sc, 0xFFFFFF, 0x000000, 2);
			shown++;
		}
	}

	/** NPC のセリフ（name が "@npc:<key>" の ChatLine）を、そのゴーストの頭上に約3秒の吹き出しで出す。画面外のゴーストは出さない。 */
	private void drawSpeech(GuiGraphicsExtractor g, Font f, ReplayPlayer.Session s, Recording r, double tClip, int w, int top, int bottom) {
		if (s.lastCamera == null || r.chat.isEmpty()) return;
		int h = g.guiHeight();
		List<int[]> placed = new ArrayList<>();
		for (Recording.ChatLine c : r.chat) {
			if (!c.name().startsWith(NpcSpeech.PREFIX)) continue;
			if (c.tick() > tClip || tClip >= c.tick() + 60) continue;
			int key;
			try { key = Integer.parseInt(c.name().substring(NpcSpeech.PREFIX.length())); }
			catch (NumberFormatException e) { continue; }
			PlaybackTimeline.GhostPose gp = null;
			for (PlaybackTimeline.GhostPose p : s.poses) if (p.key() == key) { gp = p; break; }
			if (gp == null) continue;
			PlaybackTimeline.CameraPose cam = s.lastCamera;
			double[] sp = PlaybackTimeline.project(cam.x(), cam.y(), cam.z(), s.camYaw, cam.pitch(), cam.fov(),
				gp.x(), gp.y() + 2.3, gp.z(), w, h);
			if (sp == null) continue;
			String text = c.text().length() > 30 ? c.text().substring(0, 30) + "…" : c.text();
			Component comp = Component.literal(text).withStyle(ChatFormatting.BOLD);
			int tw = f.width(comp), bw = tw + 10, bh = 15;
			int x = (int) Math.max(2, Math.min(w - bw - 2, sp[0] - bw / 2.0));
			int y = (int) sp[1] - bh - 6;
			// 重ならないよう上へずらす
			boolean moved = true;
			while (moved) {
				moved = false;
				for (int[] q : placed) {
					if (x < q[0] + q[2] && q[0] < x + bw && y < q[1] + q[3] && q[1] < y + bh) { y = q[1] - bh - 2; moved = true; }
				}
			}
			if (y < top) continue;
			placed.add(new int[] { x, y, bw, bh });
			g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xFF000000);
			g.fill(x, y, x + bw, y + bh, 0xFFFFFFFF);
			int sx = (int) sp[0];
			g.fill(sx - 2, y + bh, sx + 3, y + bh + 4, 0xFF000000);
			g.fill(sx - 1, y + bh, sx + 2, y + bh + 3, 0xFFFFFFFF);
			g.text(f, comp, x + 5, y + 4, 0xFF000000, false);
		}
	}

	// ================= 終了カード =================

	private void drawEndCard(GuiGraphicsExtractor g, Font f, ReplayPlayer.Session s, float partialTick, int w, int h) {
		float t = s.endTicks + partialTick;
		float open = Math.min(1f, t / 5f);
		int half = (int) (w / 2f * open);
		int cy = h / 2;
		g.fill(w / 2 - half, cy - 38, w / 2 + half, cy + 38, 0xFF000000 | YELLOW);
		g.fill(w / 2 - half, cy - 38, w / 2 + half, cy - 32, 0xFF000000 | RED);
		g.fill(w / 2 - half, cy + 32, w / 2 + half, cy + 38, 0xFF000000 | RED);
		if (open < 1f) return;
		float pulse = 3f + 0.25f * (float) Math.sin(t * 0.7);
		centered(g, f, tr("end_title"), w / 2f, cy - 9 * pulse / 2f - 6, pulse, 0xFFFFFF, RED, 2);
		centered(g, f, tr("end_sub"), w / 2f, cy + 18, 1.2f, 0x000000, 0xFFFFFF, 1);
	}

	// ================= 文字 =================

	/** 縁取り付きの文字（scale 倍、縁の太さ r は scale 後のピクセルではなく文字座標系）。 */
	private static void outlined(GuiGraphicsExtractor g, Font f, String s, float x, float y, float scale, int fill, int outline, int r) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		int oc = 0xFF000000 | outline;
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				if ((dx == 0 && dy == 0) || dx * dx + dy * dy > r * r + 1) continue;
				g.text(f, s, dx, dy, oc, false);
			}
		}
		g.text(f, s, 0, 0, 0xFF000000 | fill, false);
		g.pose().popMatrix();
	}

	private static void centered(GuiGraphicsExtractor g, Font f, String s, float cx, float y, float scale, int fill, int outline, int r) {
		outlined(g, f, s, cx - f.width(s) * scale / 2f, y, scale, fill, outline, r);
	}
}
