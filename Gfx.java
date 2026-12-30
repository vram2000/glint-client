package crystalaura;

import net.minecraft.client.gui.DrawContext;

/** Небольшие помощники для красивой отрисовки: скруглённые прямоугольники с градиентом. */
public final class Gfx {
	private Gfx() {}

	public static int lerp(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int a0 = (a >>> 24) & 255, r0 = (a >> 16) & 255, g0 = (a >> 8) & 255, b0 = a & 255;
		int a1 = (b >>> 24) & 255, r1 = (b >> 16) & 255, g1 = (b >> 8) & 255, b1 = b & 255;
		int ra = Math.round(a0 + (a1 - a0) * t);
		int rr = Math.round(r0 + (r1 - r0) * t);
		int rg = Math.round(g0 + (g1 - g0) * t);
		int rb = Math.round(b0 + (b1 - b0) * t);
		return (ra << 24) | (rr << 16) | (rg << 8) | rb;
	}

	public static int alpha(int c, float mul) {
		int a = Math.round(((c >>> 24) & 255) * Math.max(0f, Math.min(1f, mul)));
		return (a << 24) | (c & 0x00FFFFFF);
	}

	public static void rrect(DrawContext g, int x, int y, int w, int h, int r, int color) {
		rrect(g, x, y, w, h, r, color, color);
	}

	/** Скруглённый прямоугольник с вертикальным градиентом top -> bot. */
	public static void rrect(DrawContext g, int x, int y, int w, int h, int r, int top, int bot) {
		if (w <= 0 || h <= 0) return;
		r = Math.min(r, Math.min(w, h) / 2);
		for (int i = 0; i < h; i++) {
			int inset = 0;
			int k = Math.min(i, h - 1 - i);
			if (k < r) {
				double dy = r - k - 0.5;
				inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
			}
			int col = (top == bot) ? top : lerp(top, bot, h <= 1 ? 0f : (float) i / (h - 1));
			g.fill(x + inset, y + i, x + w - inset, y + i + 1, col);
		}
	}
}
