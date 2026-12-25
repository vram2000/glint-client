package crystalaura;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Три новогодних фона в пиксельном стиле Minecraft для главного меню (рисуются кодом). */
public final class TitleScenes {
	private TitleScenes() {}

	public static final int W = 320, H = 200;
	public static final String[] NAMES = {"Снежная ночь", "Северное сияние", "Уютная деревня"};

	private static final int[][] RECTS = new int[3][];   // x, y, w, h, цвет
	private static int[] px;

	// данные для анимации
	private static int[][] starsNight, starsAurora, starsVillage;
	private static final List<int[]> WINS = new ArrayList<>();      // x, y, w, h, дом
	private static final List<int[]> CHIMNEYS = new ArrayList<>();  // x, y
	private static final List<int[]> LIGHTS = new ArrayList<>();    // x, y, фаза

	private static final class Rng {
		int a;
		Rng(int s) { a = s; }
		double next() {
			a += 0x6D2B79F5;
			int t = a;
			t = (t ^ (t >>> 15)) * (1 | t);
			t = (t + ((t ^ (t >>> 7)) * (61 | t))) ^ t;
			return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
		}
	}

	private static int hex(String s) {
		return 0xFF000000 | Integer.parseInt(s.substring(1), 16);
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0, Math.min(1, t));
		int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
		int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
		return 0xFF000000 | ((int) Math.round(ar + (br - ar) * t) << 16)
				| ((int) Math.round(ag + (bg - ag) * t) << 8) | (int) Math.round(ab + (bb - ab) * t);
	}

	private static void R(int x, int y, int w, int h, int col) {
		for (int yy = Math.max(0, y); yy < Math.min(H, y + h); yy++) {
			for (int xx = Math.max(0, x); xx < Math.min(W, x + w); xx++) px[yy * W + xx] = col;
		}
	}

	private static void sky(double[] pos, int[] cols, int h, int band) {
		for (int y = 0; y < h; y += band) {
			double f = (double) y / h;
			int i = 0;
			while (i < pos.length - 2 && f > pos[i + 1]) i++;
			double t = (f - pos[i]) / (pos[i + 1] - pos[i]);
			R(0, y, W, band, mix(cols[i], cols[i + 1], t));
		}
	}

	private static void hills(int base, double amp, double freq, double phase, int col) {
		for (int x = 0; x < W; x++) {
			int y = (int) Math.round(base + Math.sin(x * freq + phase) * amp + Math.sin(x * freq * 2.3 + phase * 1.7) * amp * 0.4);
			R(x, y, 1, H - y, col);
		}
	}

	private static void spruce(int x, int base, int h, int dark, int light, int snow) {
		R(x - 1, base - 3, 3, 3, hex("#4a2f1a"));
		int maxW = Math.max(5, (int) Math.round(h * 0.5));
		int tiers = (int) Math.ceil((h - 3) / 5.0);
		for (int row = 0; row < h - 3; row++) {
			int tier = row / 5;
			int w = Math.max(1, (int) Math.round(maxW * (1 - (double) tier / tiers)) - (int) Math.floor((row % 5) * 0.4) + 1);
			int y = base - 3 - row;
			R(x - w, y, w * 2 + 1, 1, row % 5 < 2 ? light : dark);
			if (row % 5 == 4) R(x - w + 1, y, Math.max(1, w), 1, snow);
		}
		R(x, base - h, 1, 1, snow);
	}

	private static void ground(int y0, int col, int spark, int seed) {
		R(0, y0, W, H - y0, col);
		Rng r = new Rng(seed);
		for (int i = 0; i < 380; i++) {
			R((int) (r.next() * W), (int) (y0 + r.next() * (H - y0)), 1 + (int) (r.next() * 2), 1, spark);
		}
	}

	private static void house(int houseId, int x, int g, int w, int h, int wall, int roof, int snow) {
		R(x, g - h, w, h, wall);
		for (int i = 2; i < h; i += 4) R(x, g - h + i, w, 1, mix(wall, 0xFF000000, 0.2));
		int rh = (int) Math.round(w / 2.0) + 2;
		for (int i = 0; i < rh; i++) R(x - 3 + i, g - h - i - 1, w + 6 - 2 * i, 1, roof);
		for (int i = 0; i < rh; i++) {
			R(x - 3 + i, g - h - i - 1, 3, 1, snow);
			R(x + w + 3 - i - 3, g - h - i - 1, 3, 1, snow);
		}
		R(x - 3, g - h - 1, w + 6, 1, snow);
		R(x + w - 6, g - h - rh - 3, 4, 5, hex("#5b4a44"));
		R(x + w - 6, g - h - rh - 4, 4, 1, snow);
		R(x + (int) Math.round(w / 2.0) - 2, g - 9, 5, 9, hex("#4a2f1a"));
		int ww = 7, wh = 7;
		int[] wxs = {x + 4, x + w - ww - 4};
		for (int wx : wxs) {
			if (wx + ww < x + w && wx > x) {
				R(wx - 1, g - h + 4, ww + 2, wh + 2, hex("#2b1f1a"));
				R(wx, g - h + 5, ww, wh, hex("#3a2a14"));
				WINS.add(new int[]{wx, g - h + 5, ww, wh, houseId});
			}
		}
		CHIMNEYS.add(new int[]{x + w - 4, g - h - rh - 4, houseId});
	}

	private static int[][] stars(int seed, int n, int maxY) {
		Rng r = new Rng(seed);
		int[][] out = new int[n][3];
		for (int i = 0; i < n; i++) {
			out[i][0] = (int) Math.floor(r.next() * W);
			out[i][1] = (int) Math.floor(r.next() * maxY);
			out[i][2] = (int) Math.floor(r.next() * 600);   // фаза * 100
		}
		return out;
	}

	private static int[] toRects(int[] p) {
		List<int[]> out = new ArrayList<>();
		Map<Long, int[]> open = new HashMap<>();
		for (int y = 0; y < H; y++) {
			Map<Long, int[]> next = new HashMap<>();
			int x = 0;
			while (x < W) {
				int col = p[y * W + x];
				int x2 = x + 1;
				while (x2 < W && p[y * W + x2] == col) x2++;
				if ((col >>> 24) != 0) {
					long key = ((long) x << 40) | ((long) (x2 - x) << 32) | (col & 0xFFFFFFFFL);
					int[] r = open.get(key);
					if (r != null && r[1] + r[3] == y) {
						r[3]++;
						next.put(key, r);
					} else {
						r = new int[]{x, y, x2 - x, 1, col};
						out.add(r);
						next.put(key, r);
					}
				}
				x = x2;
			}
			open = next;
		}
		int[] flat = new int[out.size() * 5];
		for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, flat, i * 5, 5);
		return flat;
	}

	// ---------- построение сцен ----------
	private static void buildNight() {
		px = new int[W * H];
		sky(new double[]{0, 0.5, 1}, new int[]{hex("#05081e"), hex("#16226a"), hex("#3b4fa8")}, 140, 3);
		hills(124, 7, 0.022, 1, hex("#26357d"));
		hills(136, 6, 0.03, 4, hex("#b9cbff"));
		ground(152, hex("#e8f0ff"), 0xFFFFFFFF, 11);
		R(0, 152, W, 1, hex("#c7d6ff"));
		for (int dy = -13; dy <= 13; dy++) {
			for (int dx = -13; dx <= 13; dx++) {
				if (dx * dx + dy * dy <= 169) R(250 + dx, 36 + dy, 1, 1, dx * dx + dy * dy > 150 ? hex("#cfdcff") : hex("#f1f5ff"));
			}
		}
		int[][] cr = {{246, 30}, {254, 40}, {250, 46}, {243, 41}};
		for (int[] q : cr) R(q[0], q[1], 3, 2, hex("#c8d4f5"));
		Rng r = new Rng(5);
		for (int i = 0; i < 16; i++) {
			int y = 128 + (int) Math.floor(r.next() * 50);
			int x = (int) Math.floor(r.next() * W);
			int h = 22 + (int) Math.floor((y - 120) * 0.6);
			double d = Math.min(1, (y - 120) / 60.0);
			spruce(x, y, h, mix(hex("#0f3b32"), hex("#0a5a40"), d), mix(hex("#17604a"), hex("#1f8a5f"), d), hex("#f3f7ff"));
		}
		starsNight = stars(21, 70, 100);
		RECTS[0] = toRects(px);
	}

	private static void buildAurora() {
		px = new int[W * H];
		sky(new double[]{0, 0.55, 1}, new int[]{hex("#040716"), hex("#0f1240"), hex("#2a2468")}, 150, 3);
		for (int x = 0; x < W; x++) {
			int y = (int) Math.round(118 - Math.abs(Math.sin(x * 0.02 + 1)) * 34 - Math.abs(Math.sin(x * 0.05)) * 12 + 20);
			R(x, y, 1, 160 - y, hex("#0b1035"));
			if (y < 118) R(x, y, 1, 3, hex("#aab9ff"));
		}
		for (int y = 150; y < H; y += 2) R(0, y, W, 2, mix(hex("#1a2a6a"), hex("#0b1440"), (y - 150) / 50.0));
		Rng r = new Rng(8);
		for (int i = 0; i < 40; i++) R((int) (r.next() * W), (int) (152 + r.next() * 46), 6 + (int) (r.next() * 14), 1, hex("#243a82"));
		ground(168, hex("#dfe8ff"), 0xFFFFFFFF, 3);
		for (int i = 0; i < 12; i++) {
			int x = i < 6 ? 6 + i * 11 : W - 6 - (i - 6) * 11;
			int base = 160 + (i % 3) * 8, h = 40 + (i % 4) * 8;
			spruce(x, base, h, hex("#06241f"), hex("#0b3a31"), hex("#e6eeff"));
		}
		starsAurora = stars(33, 90, 90);
		RECTS[1] = toRects(px);
	}

	private static void buildVillage() {
		px = new int[W * H];
		WINS.clear();
		CHIMNEYS.clear();
		LIGHTS.clear();
		sky(new double[]{0, 0.55, 0.85, 1}, new int[]{hex("#1a1447"), hex("#6a2f94"), hex("#f08a7a"), hex("#ffc283")}, 140, 3);
		for (int dy = -9; dy <= 9; dy++) {
			for (int dx = -9; dx <= 9; dx++) {
				if (dx * dx + dy * dy <= 81 && 128 + dy < 140) R(60 + dx, 128 + dy, 1, 1, hex("#ffe2a8"));
			}
		}
		hills(128, 6, 0.02, 2, hex("#4a2d7a"));
		hills(138, 5, 0.03, 5, hex("#d9c9f5"));
		ground(150, hex("#f4ecff"), 0xFFFFFFFF, 17);
		R(0, 150, W, 1, hex("#d9c9f5"));
		house(0, 18, 156, 44, 26, hex("#8a5a3a"), hex("#a33a3a"), 0xFFFFFFFF);
		house(1, 224, 158, 50, 30, hex("#7d5234"), hex("#2f5aa8"), 0xFFFFFFFF);
		house(2, 96, 150, 32, 20, hex("#9a6a44"), hex("#8a2f6a"), 0xFFFFFFFF);
		spruce(175, 168, 78, hex("#0d4a36"), hex("#177a55"), 0xFFFFFFFF);
		R(173, 86, 5, 5, hex("#ffd84a"));
		R(175, 83, 1, 11, hex("#ffd84a"));
		R(171, 88, 9, 1, hex("#ffd84a"));
		for (int x = 0; x < W; x += 6) {
			R(x, 160, 2, 8, hex("#6b4a30"));
			R(x, 160, 2, 1, 0xFFFFFFFF);
		}
		R(0, 163, W, 1, hex("#6b4a30"));
		R(160, 166, 8, 6, hex("#d63b3b"));
		R(163, 166, 2, 6, hex("#ffd84a"));
		R(183, 168, 7, 5, hex("#3b7bd6"));
		R(185, 168, 2, 5, 0xFFFFFFFF);
		Rng r = new Rng(4);
		for (int i = 0; i < 26; i++) {
			int row = (int) Math.floor(r.next() * 60) + 8;
			int half = Math.max(2, (int) Math.round((1 - row / 70.0) * 30 * 0.5 + 3));
			int lx = 175 + (int) Math.round((r.next() * 2 - 1) * half);
			LIGHTS.add(new int[]{lx, 168 - 8 - row, (int) Math.floor(r.next() * 4)});
		}
		starsVillage = stars(9, 30, 60);
		RECTS[2] = toRects(px);
	}

	private static void ensure(int i) {
		if (RECTS[i] != null) return;
		switch (i) {
			case 0 -> buildNight();
			case 1 -> buildAurora();
			default -> buildVillage();
		}
	}

	// ---------- рисование ----------
	private static int argb(double a, int rgb) {
		return ((int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	private static void drawStars(DrawContext g, int[][] list, float t, int ox, int oy, int ps) {
		for (int[] s : list) {
			double ph = s[2] / 100.0;
			double a = 0.35 + 0.65 * (Math.sin(t * 2 + ph) * 0.5 + 0.5);
			int x = ox + s[0] * ps, y = oy + s[1] * ps;
			g.fill(x, y, x + ps, y + ps, argb(a, 0xFFFFFF));
			if (ph > 4.6) {
				int c2 = argb(a * 0.5, 0xC8DCFF);
				g.fill(x - ps, y, x + 2 * ps, y + ps, c2);
				g.fill(x, y - ps, x + ps, y + 2 * ps, c2);
			}
		}
	}

	public static void draw(DrawContext g, int sw, int sh, int idx, float t) {
		idx = Math.max(0, Math.min(2, idx));
		ensure(idx);
		int ps = Math.max(1, (int) Math.ceil(Math.max(sw / (double) W, sh / (double) H)));
		int ox = (sw - W * ps) / 2, oy = (sh - H * ps) / 2;
		int[] r = RECTS[idx];
		for (int i = 0; i < r.length; i += 5) {
			g.fill(ox + r[i] * ps, oy + r[i + 1] * ps, ox + (r[i] + r[i + 2]) * ps, oy + (r[i + 1] + r[i + 3]) * ps, r[i + 4]);
		}

		if (idx == 0) {
			drawStars(g, starsNight, t, ox, oy, ps);
			double gl = 0.06 + Math.sin(t) * 0.02;
			g.fill(ox + 228 * ps, oy + 14 * ps, ox + 272 * ps, oy + 58 * ps, argb(gl, 0xC8D7FF));
		} else if (idx == 1) {
			drawStars(g, starsAurora, t, ox, oy, ps);
			for (int x = 0; x < W; x += 2) {
				double y0 = 34 + Math.sin(x * 0.035 + t * 0.6) * 14 + Math.sin(x * 0.013 - t * 0.4) * 18;
				double k = (Math.sin(x * 0.02 + t * 0.3) + 1) / 2;
				int rr = (int) Math.round(60 + 120 * k), gg = (int) Math.round(240 - 110 * k), bb = (int) Math.round(170 + 70 * k);
				int rgb = (rr << 16) | (gg << 8) | bb;
				for (int j = 0; j < 6; j++) {
					int yy = (int) Math.round(y0 + j * 6);
					g.fill(ox + x * ps, oy + yy * ps, ox + (x + 2) * ps, oy + (yy + 6) * ps, argb(0.24 - j * 0.037, rgb));
				}
			}
		} else {
			drawStars(g, starsVillage, t, ox, oy, ps);
			for (int i = 0; i < WINS.size(); i++) {
				int[] w = WINS.get(i);
				double f = 0.85 + Math.sin(t * 6 + w[4] * 3 + i) * 0.1;
				g.fill(ox + w[0] * ps, oy + w[1] * ps, ox + (w[0] + w[2]) * ps, oy + (w[1] + w[3]) * ps, argb(f, 0xFFC85A));
				g.fill(ox + (w[0] + 1) * ps, oy + (w[1] + 1) * ps, ox + (w[0] + w[2] - 1) * ps, oy + (w[1] + 3) * ps, argb(0.9, 0xFFE6A0));
				g.fill(ox + (w[0] - 3) * ps, oy + (w[1] - 2) * ps, ox + (w[0] + w[2] + 3) * ps, oy + (w[1] + w[3] + 8) * ps, argb(0.12, 0xFFB446));
			}
			for (int i = 0; i < CHIMNEYS.size(); i++) {
				int[] ch = CHIMNEYS.get(i);
				for (int j = 0; j < 5; j++) {
					double k = (t * 0.6 + j * 0.2 + ch[2] * 0.13) % 1;
					int sz = 2 + (int) Math.round(k * 4);
					int sx = ch[0] + (int) Math.round(Math.sin(k * 6 + j) * 3);
					int sy = ch[1] - (int) Math.round(k * 30);
					g.fill(ox + sx * ps, oy + sy * ps, ox + (sx + sz) * ps, oy + (sy + sz) * ps, argb(0.5 * (1 - k), 0xE6E6FF));
				}
			}
			int[] pal = {0xFF4D5A, 0xFFD84A, 0x4DC3FF, 0xC26BFF};
			for (int i = 0; i < LIGHTS.size(); i++) {
				int[] l = LIGHTS.get(i);
				boolean on = Math.sin(t * 3 + i * 1.7) > -0.2;
				int col = on ? (0xFF000000 | pal[(l[2] + ((int) Math.floor(t * 2) % 2)) % 4]) : 0xFF2A2A40;
				g.fill(ox + l[0] * ps, oy + l[1] * ps, ox + (l[0] + 2) * ps, oy + (l[1] + 2) * ps, col);
			}
			double sg = 0.35 + Math.sin(t * 4) * 0.2;
			g.fill(ox + 170 * ps, oy + 80 * ps, ox + 181 * ps, oy + 95 * ps, argb(sg, 0xFFE678));
		}
	}
}
