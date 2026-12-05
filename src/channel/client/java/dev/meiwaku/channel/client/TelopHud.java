package dev.meiwaku.channel.client;

import dev.meiwaku.channel.net.ChannelPayloads.Telop;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 画面右に出るバラエティ番組風テロップ（「〇〇回再生突破！」「急上昇ランキング入り！」など）。 */
final class TelopHud implements HudElement {
	private static final long SHOW_MS = 5500, SLIDE_MS = 280, MAX = 4;
	private record Entry(String text, int kind, long startMs) {}
	private static final Deque<Entry> QUEUE = new ArrayDeque<>();

	static void add(String text, int kind) {
		synchronized (QUEUE) {
			QUEUE.addLast(new Entry(text, kind, System.currentTimeMillis()));
			while (QUEUE.size() > MAX) QUEUE.removeFirst();
		}
	}

	static void clear() {
		synchronized (QUEUE) { QUEUE.clear(); }
	}

	private static int bandColor(int kind) {
		return switch (kind) {
			case Telop.VIEWS -> Ui.RED;
			case Telop.TREND -> Ui.PINK;
			case Telop.SUBS -> Ui.BLUE;
			case Telop.UPLOADED -> Ui.GREEN;
			case Telop.BAN -> 0xFF111111;
			case Telop.UNBAN -> Ui.GREEN;
			case Telop.MONEY -> Ui.ORANGE;
			case Telop.WARN -> 0xFFE8590C;
			default -> Ui.BLUE;
		};
	}

	private static String tag(int kind) {
		return switch (kind) {
			case Telop.VIEWS -> "速報";
			case Telop.TREND -> "急上昇";
			case Telop.SUBS -> "祝";
			case Telop.UPLOADED -> "完了";
			case Telop.BAN -> "緊急";
			case Telop.UNBAN -> "好感度";
			case Telop.WARN -> "警告";
			default -> "お知らせ";
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Font font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		int y = h / 4;
		synchronized (QUEUE) {
			for (Iterator<Entry> it = QUEUE.iterator(); it.hasNext();) {
				Entry e = it.next();
				long age = now - e.startMs();
				if (age > SHOW_MS) { it.remove(); continue; }
				int color = bandColor(e.kind());
				int tagW = font.width(tag(e.kind())) + 10;
				int maxText = Math.max(60, w / 2 - tagW - 12);
				String text = Ui.ellipsize(font, e.text(), maxText);
				int bw = tagW + font.width(text) + 14;
				int bh = 18;
				// 右から滑り込み、終わり際に滑り出す
				double in = Math.min(1.0, age / (double) SLIDE_MS);
				double out = Math.min(1.0, Math.max(0.0, (age - (SHOW_MS - SLIDE_MS)) / (double) SLIDE_MS));
				int x = (int) (w - bw * (easeOut(in) - easeOut(out)));
				boolean blink = e.kind() == Telop.BAN && (age / 200) % 2 == 0;
				Ui.band(g, x, y, bw + 8, bh, color);
				// 先頭のラベル（白地・色文字）
				g.fill(x + 3, y + 3, x + 3 + tagW, y + bh - 3, blink ? Ui.RED : Ui.WHITE);
				Ui.outlined(g, font, tag(e.kind()), x + 8, y + 5, blink ? Ui.WHITE : Ui.shade(color, 0.9F), blink ? Ui.BLACK : Ui.WHITE);
				Ui.outlined(g, font, text, x + tagW + 8, y + 5, Ui.WHITE, Ui.shade(color, 0.3F));
				y += bh + 4;
			}
		}
	}

	private static double easeOut(double t) { return 1.0 - (1.0 - t) * (1.0 - t); }
}
