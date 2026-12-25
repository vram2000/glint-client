package crystalaura;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

/** Встроенная миникарта: вид сверху вокруг игрока, круглая, с точками игроков. */
public final class Minimap {
	private Minimap() {}

	private static int[] cols = new int[0];
	private static int[] heights = new int[0];
	private static int rad = 0;
	private static int centerX = 0, centerZ = 0;
	private static long lastTick = -100;

	/** Обновляет кэш карты (раз в 8 тиков). */
	public static void update(MinecraftClient mc, ClientPlayerEntity p, int radius) {
		ClientWorld w = mc.world;
		if (w == null) return;
		long t = w.getTime();
		if (Math.abs(t - lastTick) < 8 && rad == radius) return;
		lastTick = t;
		rad = radius;
		int n = radius * 2;
		if (cols.length != n * n) {
			cols = new int[n * n];
			heights = new int[n * n];
		}
		int px = (int) Math.floor(p.getX()), pz = (int) Math.floor(p.getZ());
		centerX = px;
		centerZ = pz;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dz = 0; dz < n; dz++) {
			for (int dx = 0; dx < n; dx++) {
				int wx = px - radius + dx, wz = pz - radius + dz;
				int idx = dz * n + dx;
				if (!w.getChunkManager().isChunkLoaded(wx >> 4, wz >> 4)) {
					cols[idx] = 0;
					heights[idx] = 0;
					continue;
				}
				int y = w.getTopY(Heightmap.Type.WORLD_SURFACE, wx, wz) - 1;
				pos.set(wx, y, wz);
				BlockState bs = w.getBlockState(pos);
				int rgb = bs.getMapColor(w, pos).color;
				cols[idx] = rgb == 0 ? 0 : (0xFF000000 | rgb);
				heights[idx] = y;
			}
		}
		// объём: светлее на подъёмах, темнее на спусках (по сравнению с северным соседом)
		for (int dz = 1; dz < n; dz++) {
			for (int dx = 0; dx < n; dx++) {
				int idx = dz * n + dx;
				if (cols[idx] == 0) continue;
				int d = heights[idx] - heights[idx - n];
				float f = d > 0 ? 1.15f : (d < 0 ? 0.82f : 1f);
				int r = Math.min(255, Math.round(((cols[idx] >> 16) & 255) * f));
				int g = Math.min(255, Math.round(((cols[idx] >> 8) & 255) * f));
				int b = Math.min(255, Math.round((cols[idx] & 255) * f));
				cols[idx] = 0xFF000000 | (r << 16) | (g << 8) | b;
			}
		}
	}

	private static int cell(int dx, int dz, int radius, int n) {
		double ax = dx - radius + 0.5, az = dz - radius + 0.5;
		if (ax * ax + az * az > (double) radius * radius) return 0;
		return cols[dz * n + dx];
	}

	/** Рисует карту в локальных координатах (0,0 - левый верх). Возвращает размер. */
	public static int[] draw(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, int radius, boolean players) {
		int n = radius * 2;
		int cellPx = 2;
		int size = n * cellPx;
		Gfx.rrect(g, -4, -4, size + 8, size + 8, (size + 8) / 2, 0xCC141838, 0xCC1C1236);

		if (cols.length == n * n && rad == radius) {
			for (int dz = 0; dz < n; dz++) {
				int dx = 0;
				while (dx < n) {
					int col = cell(dx, dz, radius, n);
					int dx2 = dx + 1;
					while (dx2 < n && cell(dx2, dz, radius, n) == col) dx2++;
					if (col != 0) g.fill(dx * cellPx, dz * cellPx, dx2 * cellPx, (dz + 1) * cellPx, col);
					dx = dx2;
				}
			}
			if (players) {
				for (PlayerEntity pl : mc.world.getPlayers()) {
					if (pl == p) continue;
					int mx = (int) Math.round((pl.getX() - centerX + radius) * cellPx);
					int my = (int) Math.round((pl.getZ() - centerZ + radius) * cellPx);
					double ax = mx / (double) cellPx - radius, az = my / (double) cellPx - radius;
					if (ax * ax + az * az > (double) radius * radius) continue;
					Gfx.rrect(g, mx - 2, my - 2, 5, 5, 2, 0xFFFF4D5A);
				}
			}
			int sx = (int) Math.round((p.getX() - centerX + radius) * cellPx);
			int sy = (int) Math.round((p.getZ() - centerZ + radius) * cellPx);
			double yaw = Math.toRadians(p.getYaw());
			for (int k = 2; k <= 8; k++) {
				int lx = sx + (int) Math.round(-Math.sin(yaw) * k);
				int ly = sy + (int) Math.round(Math.cos(yaw) * k);
				g.fill(lx, ly, lx + 1, ly + 1, 0xFFFFFFFF);
			}
			Gfx.rrect(g, sx - 2, sy - 2, 5, 5, 2, 0xFFFFD84A);
		}
		return new int[]{size, size};
	}
}
