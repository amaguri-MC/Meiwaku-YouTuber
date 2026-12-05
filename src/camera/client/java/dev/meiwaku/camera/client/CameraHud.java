package dev.meiwaku.camera.client;

import dev.meiwaku.camera.TimeFmt;
import dev.meiwaku.camera.drone.DroneMath;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * ファインダー HUD（カメラを持っている間だけ）。四隅の枠・左上の●REC と経過時間・右上の SD 残りバー。
 * 画面の左右反転はしない（文字が逆になるため）。文字はバラエティ番組風の極太縁取り。
 */
public final class CameraHud implements HudElement {
	private static final int MARGIN = 10, ARM = 30, THICK = 3;
	private static final int INK = 0xFF1A1A1A;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int RED = 0xFFE5192E;
	private static final int PINK = 0xFFE83E9A;
	private static final int BLUE = 0xFF1E6FE0;
	private static final int GREEN = 0xFF2FCB45;
	private static final int YELLOW = 0xFFFFD21E;

	// 縁取りの太さ別オフセット（内側の太い縁 → 外側の黒縁）
	private static final int[][] RING1 = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};
	private static final int[][] RING2 = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}, {-2, -1}, {-2, 1}, {2, -1}, {2, 1}, {-1, -2}, {1, -2}, {-1, 2}, {1, 2}};

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (mc.gui.hud.isHidden()) return;                        // F1
		if (mc.getDebugOverlay().showDebugScreen()) return;       // F3
		if (mc.gui.screen() != null) return;                      // 画面を開いている間は出さない
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();
		boolean rec = RecState.recording();
		if (rec) recBadge(g, font, w);
		if (RecState.stands() > 0) standBadge(g, font, w, rec ? 32 : 16);                            // 録画中は何を持っていても右上に常に出す
		if (!CameraClient.holdsCamera(mc.player)) return;
		boolean selfie = mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT && !DroneClient.controlling();
		long t = RecState.clientTicks();

		frame(g, w, h);

		int top = MARGIN + 8;
		if (rec) {
			boolean on = (t / 10) % 2 == 0;
			int x = MARGIN + 10;
			if (on) {
				disc(g, x + 7, top + 10, 8, INK);
				disc(g, x + 7, top + 10, 6, RED);
				thickText(g, font, "REC", x + 20, top, 2.0F, WHITE, RED);
			}
			thickText(g, font, TimeFmt.mmss(RecState.elapsed()), x, top + 26, 1.5F, WHITE, BLUE);
			sdBar(g, font, w, top + 22, t);
		}

		if (DroneClient.controlling()) droneHud(g, font, w, h, t);

		int cx = w / 2;
		int y = top;
		if (selfie) {
			String s = Component.translatable("meiwaku.camera.hud.selfie").getString();
			int tw = (int) (font.width(s) * 2.0F);
			thickText(g, font, s, cx - tw / 2, y, 2.0F, WHITE, PINK);
			y += 24;
		}
		if (!rec) {
			String s = Component.translatable("meiwaku.camera.hud.guide").getString();
			int tw = (int) (font.width(s) * 1.0F);
			thickText(g, font, s, cx - tw / 2, y, 1.0F, WHITE, BLUE);
		}
	}

	/** 右上: ●REC 0:12 / 0:30（赤丸は点滅）。 */
	private static void recBadge(GuiGraphicsExtractor g, Font font, int w) {
		String text = "REC " + TimeFmt.mmss(RecState.elapsed()) + " / " + TimeFmt.mmss(RecState.total());
		int tw = font.width(text);
		int x = w - 14 - tw;
		int y = 16;
		if ((RecState.clientTicks() / 10) % 2 == 0) {
			disc(g, x - 11, y + 4, 6, INK);
			disc(g, x - 11, y + 4, 4, RED);
		}
		thickText(g, font, text, x, y, 1.0F, WHITE, RED);
	}

	/** 右上: スタンド録画中 N台（赤丸点滅）。 */
	private static void standBadge(GuiGraphicsExtractor g, Font font, int w, int y) {
		String text = Component.translatable("meiwaku.camera.hud.stands", RecState.stands()).getString();
		int x = w - 14 - font.width(text);
		if ((RecState.clientTicks() / 10) % 2 == 0) {
			disc(g, x - 11, y + 4, 6, INK);
			disc(g, x - 11, y + 4, 4, RED);
		}
		thickText(g, font, text, x, y, 1.0F, WHITE, BLUE);
	}

	/** 下中央: ドローンの電池・高度・距離。 */
	private static void droneHud(GuiGraphicsExtractor g, Font font, int w, int h, long t) {
		int barW = 120, barH = 10;
		int x = w / 2 - barW / 2;
		int y = h - 70;
		String title = Component.translatable("meiwaku.camera.hud.drone").getString();
		thickText(g, font, title, w / 2 - (int) (font.width(title) * 1.5F) / 2, y - 24, 1.5F, WHITE, GREEN);
		float frac = DroneMath.batteryFraction(DroneClient.battery());
		g.fill(x - 2, y - 2, x + barW + 2, y + barH + 2, INK);
		g.fill(x - 1, y - 1, x + barW + 1, y + barH + 1, WHITE);
		g.fill(x, y, x + barW, y + barH, 0xFF3A3A44);
		int color = frac > 0.5F ? GREEN : frac > 0.2F ? YELLOW : ((t / 5) % 2 == 0 ? RED : 0xFF8A1020);
		g.fill(x, y, x + Math.round(barW * frac), y + barH, color);
		String stats = Component.translatable("meiwaku.camera.hud.drone_stats", DroneClient.height(), DroneClient.distance(), (int) DroneMath.MAX_RANGE).getString();
		thickText(g, font, stats, w / 2 - font.width(stats) / 2, y + 16, 1.0F, WHITE, BLUE);
		String back = Component.translatable("meiwaku.camera.hud.drone_back").getString();
		thickText(g, font, back, w / 2 - font.width(back) / 2, y + 28, 1.0F, WHITE, INK);
	}

	/** 右上: SD 残り時間のバー。 */
	private static void sdBar(GuiGraphicsExtractor g, Font font, int w, int top, long t) {
		int cap = RecState.capacity();
		int remain = RecState.remaining();
		float frac = Math.max(0.0F, Math.min(1.0F, remain / (float) cap));
		int barW = 96, barH = 10;
		int x = w - MARGIN - 10 - barW;
		String label = "SD";
		thickText(g, font, label, x, top, 1.5F, WHITE, BLUE);
		String left = Component.translatable("meiwaku.camera.hud.sd_left", TimeFmt.mmss(remain)).getString();
		int lw = (int) (font.width(left) * 1.0F);
		thickText(g, font, left, x + barW - lw, top + 2, 1.0F, WHITE, INK);
		int by = top + 16;
		g.fill(x - 2, by - 2, x + barW + 2, by + barH + 2, INK);
		g.fill(x - 1, by - 1, x + barW + 1, by + barH + 1, WHITE);
		g.fill(x, by, x + barW, by + barH, 0xFF3A3A44);
		int color = frac > 0.5F ? GREEN : frac > 0.2F ? YELLOW : ((t / 5) % 2 == 0 ? RED : 0xFF8A1020);
		g.fill(x, by, x + Math.round(barW * frac), by + barH, color);
	}

	/** 四隅の枠（白＋黒縁）。 */
	private static void frame(GuiGraphicsExtractor g, int w, int h) {
		corner(g, MARGIN, MARGIN, 1, 1);
		corner(g, w - MARGIN, MARGIN, -1, 1);
		corner(g, MARGIN, h - MARGIN, 1, -1);
		corner(g, w - MARGIN, h - MARGIN, -1, -1);
	}

	/** (cx,cy) が枠の角、(sx,sy) が内側への向き。縁を先に描いてから白を重ねる。 */
	private static void corner(GuiGraphicsExtractor g, int cx, int cy, int sx, int sy) {
		int[][] bars = {{cx, cy, cx + sx * ARM, cy + sy * THICK}, {cx, cy, cx + sx * THICK, cy + sy * ARM}};
		for (int[] b : bars) g.fill(Math.min(b[0], b[2]) - 1, Math.min(b[1], b[3]) - 1, Math.max(b[0], b[2]) + 1, Math.max(b[1], b[3]) + 1, INK);
		for (int[] b : bars) g.fill(Math.min(b[0], b[2]), Math.min(b[1], b[3]), Math.max(b[0], b[2]), Math.max(b[1], b[3]), WHITE);
	}

	/** 塗りつぶしの円（走査線）。 */
	private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			double half = Math.sqrt(Math.max(0.0, r * r - (dy + 0.0) * (dy + 0.0)));
			int hw = (int) Math.round(half);
			g.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, color);
		}
	}

	/** 極太縁取り文字: 外側に黒、内側に色の縁、中が fill。scale 倍で拡大。 */
	private static void thickText(GuiGraphicsExtractor g, Font font, String text, int x, int y, float scale, int fill, int border) {
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) y);
		g.pose().scale(scale, scale);
		for (int[] o : RING2) g.text(font, text, o[0], o[1], INK, false);
		for (int[] o : RING1) g.text(font, text, o[0], o[1], border, false);
		g.text(font, text, 0, 0, fill, false);
		g.pose().popMatrix();
	}
}
