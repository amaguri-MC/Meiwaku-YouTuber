package dev.meiwaku.channel.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** バラエティ番組風の部品（極太縁取り文字・原色の帯・自作ボタン）。 */
final class Ui {
	static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF141414, GREY = 0xFFBDBDBD;
	static final int RED = 0xFFE5322D, BLUE = 0xFF2563EB, YELLOW = 0xFFFFD60A, GREEN = 0xFF22B14C, PINK = 0xFFFF3D9A, ORANGE = 0xFFFF8A00;
	static final int BG = 0xFF2A1458, BG_STRIPE = 0xFF341A6E;

	/** 明るさを変える（f<1 で暗く、f>1 で明るく）。 */
	static int shade(int argb, float f) {
		int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * f));
		int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * f));
		int b = Math.min(255, Math.round((argb & 0xFF) * f));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	/** 縁取り文字（太い縁を 8 方向 + 2 倍距離で作る）。 */
	static void outlined(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color, int outline) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (dx != 0 || dy != 0) g.text(font, s, x + dx, y + dy, outline, false);
			}
		}
		g.text(font, s, x + 2, y + 1, outline, false);
		g.text(font, s, x, y, color, false);
	}

	static void outlinedScaled(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color, int outline, float scale) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		outlined(g, font, s, 0, 0, color, outline);
		g.pose().popMatrix();
	}

	static int width(Font font, String s, float scale) { return Math.round(font.width(s) * scale); }

	/** 中央揃えの縁取り文字。 */
	static void outlinedCentered(GuiGraphicsExtractor g, Font font, String s, int cx, int y, int color, int outline, float scale) {
		outlinedScaled(g, font, s, cx - width(font, s, scale) / 2, y, color, outline, scale);
	}

	/** 不透明な帯（太い暗縁 + 上に明るい線）。 */
	static void band(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + h, shade(color, 0.45F));
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, color);
		g.fill(x + 2, y + 2, x + w - 2, y + 4, shade(color, 1.25F));
	}

	/** 白い太枠つきの面。 */
	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + h, WHITE);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, BLACK);
		g.fill(x + 3, y + 3, x + w - 3, y + h - 3, color);
	}

	/** 自作ボタン（灰色にしない）。 */
	static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, int color, boolean hover, boolean enabled) {
		int c = enabled ? (hover ? shade(color, 1.18F) : color) : 0xFF6B6B7A;
		int dark = shade(c, 0.45F);
		g.fill(x, y + 2, x + w, y + h, dark);                 // 影
		int lift = hover && enabled ? 1 : 0;
		g.fill(x, y - lift, x + w, y + h - 2 - lift, dark);   // 縁
		g.fill(x + 1, y + 1 - lift, x + w - 1, y + h - 3 - lift, c);
		g.fill(x + 1, y + 1 - lift, x + w - 1, y + 3 - lift, shade(c, 1.3F));
		int tx = x + (w - font.width(label)) / 2;
		int ty = y + (h - 2 - font.lineHeight) / 2 - lift + 1;
		outlined(g, font, label, tx, ty, enabled ? WHITE : 0xFFC9C9D6, shade(c, 0.35F));
	}

	/** 上向きの三角（伸びている印）。 */
	static void arrowUp(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x + 3, y, x + 4, y + 1, color);
		g.fill(x + 2, y + 1, x + 5, y + 2, color);
		g.fill(x + 1, y + 2, x + 6, y + 3, color);
		g.fill(x, y + 3, x + 7, y + 4, color);
		g.fill(x + 2, y + 4, x + 5, y + 8, color);
	}

	static String ellipsize(Font font, String s, int maxWidth) {
		if (font.width(s) <= maxWidth) return s;
		String cut = font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("…")));
		return cut + "…";
	}

	static String time(int ticks) {
		int sec = Math.max(0, ticks / 20);
		return (sec / 60) + ":" + String.format("%02d", sec % 60);
	}

	static String ago(int seconds) {
		if (seconds < 60) return seconds + "秒前";
		if (seconds < 3600) return (seconds / 60) + "分前";
		if (seconds < 86400) return (seconds / 3600) + "時間前";
		return (seconds / 86400) + "日前";
	}

	private Ui() {}
}
