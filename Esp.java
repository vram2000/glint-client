package crystalaura;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ESP, Tracers, Name Tags, Item ESP, China Hat, Breadcrumbs, Block Overlay, Custom Crosshair,
 * Player Chams (подсветка), Damage Particles. Всё рисуется поверх экрана через проекцию.
 */
public final class Esp {
	private Esp() {}

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int BG1 = 0xC8141838;
	private static final int BG2 = 0xC81C1236;

	private static long lastTickNs = System.nanoTime();
	private static final List<Vec3d> TRAIL = new ArrayList<>();
	private static List<ItemEntity> items = new ArrayList<>();
	private static boolean chamsApplied = false;
	private static final Map<Integer, Integer> LAST_HURT = new HashMap<>();
	private static double lx = Double.NaN, lz = Double.NaN;

	public static volatile double speedBps = 0;
	public static volatile double distance = 0;
	public static final long SESSION_START = System.currentTimeMillis();

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.of("crystalaura", "esp"), Esp::render);
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, orig -> (g, t) -> {
			if (Config.get().ccEnabled) drawCrosshair(g);
			else orig.render(g, t);
		});
	}

	// ---------- такт ----------
	public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		lastTickNs = System.nanoTime();

		if (!Double.isNaN(lx)) {
			double d = Math.hypot(p.getX() - lx, p.getZ() - lz);
			speedBps = speedBps * 0.6 + d * 20 * 0.4;
			if (d < 20) distance += d;
		}
		lx = p.getX();
		lz = p.getZ();

		if (c.crumbsEnabled) {
			Vec3d cur = new Vec3d(p.getX(), p.getY() + 0.1, p.getZ());
			if (TRAIL.isEmpty() || TRAIL.get(TRAIL.size() - 1).squaredDistanceTo(cur) > 0.04) TRAIL.add(cur);
			while (TRAIL.size() > Math.max(10, c.crumbsLen)) TRAIL.remove(0);
		} else if (!TRAIL.isEmpty()) {
			TRAIL.clear();
		}

		if (c.itemEspEnabled && mc.world.getTime() % 5 == 0) {
			items = mc.world.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(40), e -> true);
		} else if (!c.itemEspEnabled) {
			items = new ArrayList<>();
		}

		// Chams: подсвечиваем игроков (видны сквозь стены)
		if (c.chamsEnabled) {
			for (PlayerEntity pl : mc.world.getPlayers()) {
				if (pl != p && !pl.isGlowing()) pl.setGlowing(true);
			}
			chamsApplied = true;
		} else if (chamsApplied) {
			for (PlayerEntity pl : mc.world.getPlayers()) pl.setGlowing(false);
			chamsApplied = false;
		}

		// Damage Particles
		if (c.dpEnabled) {
			for (PlayerEntity pl : mc.world.getPlayers()) {
				int prev = LAST_HURT.getOrDefault(pl.getId(), 0);
				if (pl.hurtTime == pl.maxHurtTime && pl.maxHurtTime > 0 && prev != pl.maxHurtTime) {
					for (int i = 0; i < 10; i++) {
						mc.world.addParticle(
    ParticleTypes.CRIT,
    false,
    false,
    pl.getX(),
    pl.getY() + pl.getHeight() * 0.6,
    pl.getZ(),
    (Math.random() - 0.5) * 0.6,
    Math.random() * 0.5,
    (Math.random() - 0.5) * 0.6
);
					}
				}
				LAST_HURT.put(pl.getId(), pl.hurtTime);
			}
		}
	}

	// ---------- камера ----------
	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static Vec3d[] camEye = new Vec3d[1];
	private static float camYaw, camPitch;

	private static void camera(MinecraftClient mc, ClientPlayerEntity p, double pt) {
    if (Freecam.active) {
        camEye[0] = new Vec3d(Freecam.x, Freecam.y, Freecam.z);
        camYaw = Freecam.yaw;
        camPitch = Freecam.pitch;
        return;
    }

    Vec3d eye = new Vec3d(
        p.getX(),
        p.getY() + p.getStandingEyeHeight(),
        p.getZ()
    );

    float yaw = p.getYaw();
    float pitch = p.getPitch();

    if (Freelook.active) {
        yaw = Freelook.yaw;
        pitch = Freelook.pitch;
    }

    Perspective per = mc.options.getPerspective();

    if (per != Perspective.FIRST_PERSON) {
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);

        Vec3d f = new Vec3d(
            -Math.sin(yr) * Math.cos(pr),
            -Math.sin(pr),
            Math.cos(yr) * Math.cos(pr)
        );

        if (per == Perspective.THIRD_PERSON_BACK) {
            eye = eye.subtract(f.multiply(4.0));
        } else {
            eye = eye.add(f.multiply(4.0));
            yaw += 180f;
            pitch = -pitch;
        }
    }

    camEye[0] = eye;
    camYaw = yaw;
    camPitch = pitch;
}
	// ---------- рисование ----------
private static void drawBox(...)
		Vec3d eye = new Vec3d(lerp(p.prevX, p.getX(), pt), lerp(p.prevY, p.getY(), pt) + p.getStandingEyeHeight(), lerp(p.prevZ, p.getZ(), pt));
		float yaw = p.prevYaw + MathHelper.wrapDegrees(p.getYaw() - p.prevYaw) * (float) pt;
		float pitch = p.prevPitch + (p.getPitch() - p.prevPitch) * (float) pt;
		if (Freelook.active) {
			yaw = Freelook.yaw;
			pitch = Freelook.pitch;
		}
		Perspective per = mc.options.getPerspective();
		if (per != Perspective.FIRST_PERSON) {
			double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
			Vec3d f = new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
			if (per == Perspective.THIRD_PERSON_BACK) {
				eye = eye.subtract(f.multiply(4.0));
			} else {
				eye = eye.add(f.multiply(4.0));
				yaw += 180f;
				pitch = -pitch;
			}
		}
		camEye[0] = eye;
		camYaw = yaw;
		camPitch = pitch;
	}

	// ---------- рисование ----------
	private static void drawBox(DrawContext g, int x1, int y1, int x2, int y2, int col) {
		g.fill(x1, y1, x2, y1 + 1, col);
		g.fill(x1, y2 - 1, x2, y2, col);
		g.fill(x1, y1, x1 + 1, y2, col);
		g.fill(x2 - 1, y1, x2, y2, col);
	}

	private static void render(DrawContext g, RenderTickCounter tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Config c = Config.get();
		ClientPlayerEntity p = mc.player;
		if (p == null || mc.world == null || mc.options.hudHidden || mc.currentScreen != null) return;
		boolean any = c.espEnabled || c.tracersEnabled || c.tagsEnabled || c.itemEspEnabled || c.chinaEnabled || c.crumbsEnabled || c.boEnabled;
		if (!any) return;

		TextRenderer tr = mc.textRenderer;
		int W = mc.getWindow().getScaledWidth(), H = mc.getWindow().getScaledHeight();
		double pt = Math.min(1.0, (System.nanoTime() - lastTickNs) / 50_000_000.0);
		camera(mc, p, pt);
		Vec3d eye = camEye[0];
		double vfov = Math.toRadians(mc.options.getFov().getValue());
		float time = System.nanoTime() / 1_000_000_000f;

		// --- игроки: ESP, Tracers, Name Tags ---
		if (c.espEnabled || c.tracersEnabled || c.tagsEnabled) {
			for (PlayerEntity pl : mc.world.getPlayers()) {
				if (pl == p || !pl.isAlive() || pl.isSpectator()) continue;
				double x = pl.getX(), y = pl.getY(), z = pl.getZ();
				double hw = pl.getWidth() / 2.0, hh = pl.getHeight();
				double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
				boolean ok = true;
				for (int i = 0; i < 8; i++) {
					Vec3d corner = new Vec3d(x + ((i & 1) == 0 ? -hw : hw), y + ((i & 2) == 0 ? 0 : hh), z + ((i & 4) == 0 ? -hw : hw));
					double[] s = Proj.project(corner, eye, camYaw, camPitch, vfov, W, H);
					if (s == null) {
						ok = false;
						break;
					}
					minX = Math.min(minX, s[0]);
					maxX = Math.max(maxX, s[0]);
					minY = Math.min(minY, s[1]);
					maxY = Math.max(maxY, s[1]);
				}
				if (!ok) continue;
				boolean friend = CrystalAuraClient.isFriend(pl);
				int col = friend ? 0xFF59E3A5 : Gfx.lerp(ACC1, ACC2, (float) (Math.sin(time * 1.5) * 0.5 + 0.5));
				int bx1 = (int) minX, by1 = (int) minY, bx2 = (int) maxX, by2 = (int) maxY;

				if (c.espEnabled && c.espBox) drawBox(g, bx1, by1, bx2, by2, col);
				if (c.espEnabled && c.espHealth) {
					float frac = Math.max(0f, Math.min(1f, pl.getHealth() / Math.max(1f, pl.getMaxHealth())));
					int bh = by2 - by1;
					g.fill(bx1 - 4, by1, bx1 - 2, by2, 0x88000000);
					g.fill(bx1 - 4, by2 - (int) (bh * frac), bx1 - 2, by2, Gfx.lerp(0xFFFF4D5A, 0xFF59E3A5, frac));
				}
				if (c.tracersEnabled) {
					Proj.line(g, W / 2.0, H / 2.0, (minX + maxX) / 2, maxY, Gfx.alpha(col, 0.8f), 1);
				}
				if (c.tagsEnabled) {
					String tag = pl.getName().getString() + "  " + Math.round(pl.getHealth()) + "hp  " + Math.round(Math.sqrt(p.squaredDistanceTo(pl))) + "m";
					int tw = tr.getWidth(tag) + 10;
					int tx = (bx1 + bx2) / 2 - tw / 2, ty = by1 - 14;
					Gfx.rrect(g, tx, ty, tw, 12, 5, BG1, BG2);
					g.drawTextWithShadow(tr, tag, tx + 5, ty + 2, friend ? 0xFF59E3A5 : 0xFFF2F4FF);
				}
			}
		}

		// --- Item ESP ---
		if (c.itemEspEnabled) {
			for (ItemEntity it : items) {
			double x = it.getX(), y = it.getY() + 0.25, z = it.getZ();
				double[] s = Proj.project(new Vec3d(x, y, z), eye, camYaw, camPitch, vfov, W, H);
				if (s == null) continue;
				String label = it.getStack().getName().getString() + (it.getStack().getCount() > 1 ? " x" + it.getStack().getCount() : "");
				int tw = tr.getWidth(label) + 8;
				Gfx.rrect(g, (int) s[0] - tw / 2, (int) s[1] - 6, tw, 12, 5, BG1, BG2);
				g.drawTextWithShadow(tr, label, (int) s[0] - tw / 2 + 4, (int) s[1] - 4, 0xFFFFD84A);
			}
		}

		// --- China Hat ---
		if (c.chinaEnabled) {
			boolean third = mc.options.getPerspective() != Perspective.FIRST_PERSON || Freecam.active;
			for (PlayerEntity pl : mc.world.getPlayers()) {
				boolean self = pl == p;
				if (self && !third) continue;
				if (!self && !c.chinaOthers) continue;
				double x = pl.getX(), y = pl.getY() + pl.getHeight() + 0.05, z = pl.getZ();
				double[] apex = Proj.project(new Vec3d(x, y + 0.5, z), eye, camYaw, camPitch, vfov, W, H);
				if (apex == null) continue;
				double[] prevPt = null;
				int n = 18;
				for (int i = 0; i <= n; i++) {
					double a = i * Math.PI * 2 / n;
					double[] s = Proj.project(new Vec3d(x + Math.cos(a) * 0.5, y, z + Math.sin(a) * 0.5), eye, camYaw, camPitch, vfov, W, H);
					if (s != null) {
						int col = Gfx.lerp(ACC1, ACC2, (float) (Math.sin(time * 2 + a) * 0.5 + 0.5));
						if (prevPt != null) Proj.line(g, prevPt[0], prevPt[1], s[0], s[1], col, 1);
						if (i % 2 == 0) Proj.line(g, apex[0], apex[1], s[0], s[1], Gfx.alpha(col, 0.7f), 1);
					}
					prevPt = s;
				}
			}
		}

		// --- Breadcrumbs ---
		if (c.crumbsEnabled && TRAIL.size() > 1) {
			double[] prev = null;
			for (int i = 0; i < TRAIL.size(); i++) {
				double[] s = Proj.project(TRAIL.get(i), eye, camYaw, camPitch, vfov, W, H);
				if (s != null && prev != null) {
					float k = (float) i / TRAIL.size();
					Proj.line(g, prev[0], prev[1], s[0], s[1], Gfx.alpha(Gfx.lerp(ACC1, ACC2, k), 0.25f + 0.75f * k), 1);
				}
				prev = s;
			}
		}

		// --- Block Overlay ---
		if (c.boEnabled && mc.crosshairTarget instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
			BlockPos b = bh.getBlockPos();
			double[][] pts = new double[8][];
			boolean ok = true;
			for (int i = 0; i < 8 && ok; i++) {
				pts[i] = Proj.project(new Vec3d(b.getX() + (i & 1), b.getY() + ((i >> 1) & 1), b.getZ() + ((i >> 2) & 1)),
						eye, camYaw, camPitch, vfov, W, H);
				if (pts[i] == null) ok = false;
			}
			if (ok) {
				int col = Gfx.lerp(ACC1, ACC2, (float) (Math.sin(time * 2) * 0.5 + 0.5));
				int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
				for (int[] e : edges) Proj.line(g, pts[e[0]][0], pts[e[0]][1], pts[e[1]][0], pts[e[1]][1], col, 1);
			}
		}
	}

	// ---------- свой прицел ----------
	private static void drawCrosshair(DrawContext g) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Config c = Config.get();
		int cx = mc.getWindow().getScaledWidth() / 2, cy = mc.getWindow().getScaledHeight() / 2;
		boolean onTarget = mc.targetedEntity != null;
		int col = onTarget ? 0xFFFF4D5A : 0xFFFFFFFF;
		int gap = c.ccGap, len = c.ccSize;
		switch (c.ccStyle) {
			case 1 -> Gfx.rrect(g, cx - 1, cy - 1, 3, 3, 1, col);
			case 2 -> {
				int r = gap + len;
				for (int i = 0; i < 28; i++) {
					double a = i * Math.PI * 2 / 28;
					g.fill(cx + (int) Math.round(Math.cos(a) * r), cy + (int) Math.round(Math.sin(a) * r),
							cx + (int) Math.round(Math.cos(a) * r) + 1, cy + (int) Math.round(Math.sin(a) * r) + 1, col);
				}
				g.fill(cx, cy, cx + 1, cy + 1, col);
			}
			default -> {
				g.fill(cx - gap - len, cy, cx - gap, cy + 1, col);
				g.fill(cx + gap + 1, cy, cx + gap + len + 1, cy + 1, col);
				g.fill(cx, cy - gap - len, cx + 1, cy - gap, col);
				g.fill(cx, cy + gap + 1, cx + 1, cy + gap + len + 1, col);
			}
		}
	}
}
