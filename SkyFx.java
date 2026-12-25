package crystalaura;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Эффекты неба поверх обзора: цветная подсветка, звёзды (привязаны к миру) и метеориты.
 * Рисуются только над линией горизонта и только когда над игроком открытое небо.
 */
public final class SkyFx {
	private SkyFx() {}

	private static final class Meteor {
		double x, y, vx, vy, age, life;
	}

	private static final List<Meteor> METEORS = new ArrayList<>();
	private static final double[][] STARS = new double[170][3];   // азимут, высота (град.), фаза
	private static final Random RND = new Random();
	private static long last = System.nanoTime();

	static {
		Random r = new Random(77);
		for (double[] s : STARS) {
			s[0] = r.nextDouble() * 360.0;
			s[1] = 2 + r.nextDouble() * 86;
			s[2] = r.nextDouble() * 6.28;
		}
	}

	private static final int[][] TINTS = {
			{0, 0},
			{0xFF3B1E8A, 0xFF1A4FD8},   // космос
			{0xFFFF5FA8, 0xFFFF9A5F},   // розовый закат
			{0xFF1ED8A4, 0xFF2A7BFF},   // изумрудное сияние
			{0xFFFFC84A, 0xFFFF7A3D}    // золото
	};

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.of("crystalaura", "skyfx"), SkyFx::render);
	}

	private static void render(DrawContext g, RenderTickCounter tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Config c = Config.get();
		if (!c.skyFx || mc.player == null || mc.world == null || mc.options.hudHidden || mc.currentScreen != null) return;
		if (!World.OVERWORLD.equals(mc.world.getRegistryKey())) return;
		if (!mc.world.isSkyVisible(mc.player.getBlockPos())) return;

		int W = mc.getWindow().getScaledWidth();
		int H = mc.getWindow().getScaledHeight();
		double th = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
		double pitch = Math.toRadians(mc.player.getPitch());
		double yaw = mc.player.getYaw();
		int hy = (int) Math.round(H / 2.0 - (H / 2.0) * Math.tan(pitch) / th);
		hy = Math.min(hy, H);
		if (hy <= 6) return;

		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		float t = now / 1_000_000_000f;

		// цветная подсветка: сильнее вверху, к горизонту затухает
		int tint = Math.max(0, Math.min(TINTS.length - 1, c.skyTint));
		if (tint > 0 && c.skyTintA > 0.01) {
			for (int y = 0; y < hy; y += 3) {
				float f = (float) y / hy;
				float a = (float) (c.skyTintA * Math.pow(1f - f, 1.2));
				int col = Gfx.lerp(TINTS[tint][0], TINTS[tint][1], f);
				g.fill(0, y, W, Math.min(y + 3, hy), Gfx.alpha(col, a));
			}
		}

		// звёзды, привязанные к направлению взгляда
		if (c.skyStars) {
			double tanH = th * W / H;
			for (double[] s : STARS) {
				double az = MathHelper.wrapDegrees((float) (s[0] - yaw));
				if (Math.abs(az) > 80) continue;
				double ang = Math.toRadians(s[1]) + pitch;
				if (ang >= 1.5 || ang <= -1.5) continue;
				int x = (int) Math.round(W / 2.0 + (W / 2.0) * Math.tan(Math.toRadians(az)) / tanH);
				int y = (int) Math.round(H / 2.0 - (H / 2.0) * Math.tan(ang) / th);
				if (x < 0 || x >= W || y < 0 || y >= hy - 2) continue;
				float a = (float) (0.45 + 0.55 * (Math.sin(t * 2 + s[2]) * 0.5 + 0.5));
				int sz = s[2] > 5 ? 2 : 1;
				g.fill(x, y, x + sz, y + sz, Gfx.alpha(0xFFFFFFFF, a));
			}
		}

		// метеориты
		if (c.skyMeteors) {
			if (RND.nextDouble() < c.skyMeteorRate * dt) {
				Meteor m = new Meteor();
				m.x = RND.nextDouble() * W;
				m.y = RND.nextDouble() * hy * 0.5;
				double dir = RND.nextBoolean() ? 1 : -1;
				m.vx = dir * (140 + RND.nextDouble() * 120);
				m.vy = 70 + RND.nextDouble() * 90;
				m.life = 0.6 + RND.nextDouble() * 0.6;
				METEORS.add(m);
			}
			for (int i = METEORS.size() - 1; i >= 0; i--) {
				Meteor m = METEORS.get(i);
				m.age += dt;
				m.x += m.vx * dt;
				m.y += m.vy * dt;
				if (m.age > m.life || m.y > hy - 3) {
					METEORS.remove(i);
					continue;
				}
				float k = (float) (1 - m.age / m.life);
				double len = Math.hypot(m.vx, m.vy);
				for (int j = 0; j < 12; j++) {
					int px = (int) Math.round(m.x - m.vx / len * j * 2.2);
					int py = (int) Math.round(m.y - m.vy / len * j * 2.2);
					if (py < 0 || py >= hy - 2) continue;
					float a = k * (1f - j / 12f);
					int col = j < 2 ? 0xFFFFFFFF : 0xFFA8D8FF;
					g.fill(px, py, px + 2, py + 2, Gfx.alpha(col, a));
				}
			}
		}
	}
}
