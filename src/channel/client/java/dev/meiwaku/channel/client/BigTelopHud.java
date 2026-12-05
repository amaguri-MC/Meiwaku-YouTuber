package dev.meiwaku.channel.client;

import dev.meiwaku.channel.net.ChannelPayloads.Celebrate;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 画面いっぱいの大テロップ（「迷惑系YouTuber デビュー！」「祝 チャンネル登録者10万人突破！」）+ 紙吹雪。 */
final class BigTelopHud implements HudElement {
	private static final long SHOW_MS = 6500, POP_MS = 380, FADE_MS = 600;
	private static final int[] CONFETTI = {0xFFE5322D, 0xFFFFD60A, 0xFF22B14C, 0xFF2563EB, 0xFFFF3D9A, 0xFFFFFFFF};
	private static String title = "", sub = "";
	private static int kind;
	private static long start;

	static void show(String t, String s, int k) {
		title = t;
		sub = s;
		kind = k;
		start = System.currentTimeMillis();
	}

	static void clear() { start = 0; }

	private static double hash(int i, int salt) {
		double v = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
		return v - Math.floor(v);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (start == 0) return;
		long age = System.currentTimeMillis() - start;
		if (age > SHOW_MS) { start = 0; return; }
		Font f = Minecraft.getInstance().font;
		int w = g.guiWidth(), h = g.guiHeight();
		double fadeIn = Math.min(1.0, age / (double) POP_MS);
		double fadeOut = Math.min(1.0, Math.max(0.0, (age - (SHOW_MS - FADE_MS)) / (double) FADE_MS));
		double vis = Math.max(0.0, fadeIn - fadeOut);
		int a = (int) (0x99 * vis);
		g.fill(0, 0, w, h, (a << 24) | 0x100820);

		int band0 = kind == Celebrate.GOLD ? Ui.YELLOW : kind == Celebrate.SILVER ? 0xFFB8C4D8 : Ui.RED;
		int band = kind == Celebrate.BAN ? 0xFF111111 : band0;
		int textColor = kind == Celebrate.START || kind == Celebrate.BAN ? Ui.YELLOW : Ui.WHITE;
		int outline = kind == Celebrate.BAN ? 0xFF3A0A0A : kind == Celebrate.START ? 0xFF5A0F0C : kind == Celebrate.GOLD ? 0xFF8A5A00 : 0xFF2B3550;
		int bh = (int) (64 * easeOutBack(fadeIn) * (1.0 - fadeOut));
		int cy = h / 2 - 6;
		if (bh > 4) {
			g.fill(0, cy - bh / 2 - 5, w, cy + bh / 2 + 5, Ui.WHITE);
			Ui.band(g, 0, cy - bh / 2, w, bh, band);
		}
		// 紙吹雪（原色の細片が降る）
		double t = age / 1000.0;
		for (int i = 0; i < (kind == Celebrate.BAN ? 0 : 110); i++) {
			double x = hash(i, 1) * w + Math.sin(t * 2.5 + i) * 10;
			double y = (t * (40 + hash(i, 2) * 70) + hash(i, 3) * h) % (h + 12) - 6;
			int cw = 3 + (i % 2), ch = 5 - (i % 2);
			if ((int) (t * 6 + i) % 3 == 0) { int tmp = cw; cw = ch; ch = tmp; }  // ひらひら
			int c = CONFETTI[i % CONFETTI.length];
			int xi = (int) x, yi = (int) y;
			g.fill(xi, yi, xi + cw, yi + ch, c);
		}
		if (vis <= 0.05) return;
		float scale = (float) Math.min(3.0, (w - 24.0) / Math.max(1, f.width(title)));
		scale = (float) (scale * easeOutBack(fadeIn) * (1.0 - fadeOut));
		if (scale > 0.2F) Ui.outlinedCentered(g, f, title, w / 2, cy - (int) (f.lineHeight * scale / 2), textColor, outline, scale);
		if (!sub.isEmpty() && fadeOut < 0.5) {
			float ss = Math.min(1.6F, (w - 24.0F) / Math.max(1, f.width(sub)));
			Ui.outlinedCentered(g, f, sub, w / 2, cy + 40, Ui.WHITE, 0xFF000000 | (outline & 0xFFFFFF), ss);
		}
	}

	private static double easeOutBack(double x) {
		double c1 = 1.70158, c3 = c1 + 1;
		return 1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2);
	}
}
