package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Vec3d;

/** Проекция точки мира на экран (без доступа к матрицам рендера: чистая математика по позиции и углам камеры). */
public final class Proj {
	private Proj() {}

	/** Возвращает {x, y, глубина} в координатах интерфейса или null, если точка за спиной. */
	public static double[] project(Vec3d w, Vec3d eye, double yawDeg, double pitchDeg, double vfov, int W, int H) {
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		double dx = w.x - eye.x, dy = w.y - eye.y, dz = w.z - eye.z;
		double zc = dx * fx + dy * fy + dz * fz;
		if (zc < 0.05) return null;
		double xc = dx * rx + dy * ry + dz * rz;
		double yc = dx * ux + dy * uy + dz * uz;
		double th = Math.tan(vfov / 2.0);
		double sx = W / 2.0 + (xc / zc) / (th * W / H) * (W / 2.0);
		double sy = H / 2.0 - (yc / zc) / th * (H / 2.0);
		if (Math.abs(sx) > W * 6 || Math.abs(sy) > H * 6) return null;
		return new double[]{sx, sy, zc};
	}

	public static void line(DrawContext g, double x1, double y1, double x2, double y2, int color, int th) {
		double dx = x2 - x1, dy = y2 - y1;
		double len = Math.hypot(dx, dy);
		if (len < 0.5) return;
		int steps = Math.min(900, (int) (len / Math.max(1, th)) + 1);
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			int x = (int) Math.round(x1 + dx * t), y = (int) Math.round(y1 + dy * t);
			g.fill(x, y, x + th, y + th, color);
		}
	}
}
