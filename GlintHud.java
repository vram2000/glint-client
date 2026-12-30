package crystalaura;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HUD: элементы можно перетаскивать мышью и менять колёсиком, пока открыт чат.
 * Броня и предметы без фона, зелья, кулдауны предметов, миникарта.
 */
public final class GlintHud {
	private GlintHud() {}

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int BG1 = 0xC8141838;
	private static final int BG2 = 0xC81C1236;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private static final String[] ORDER = {"watermark", "coords", "modules", "minimap", "armor", "items", "potions", "cooldowns", "target", "ores", "keys", "cps", "ping", "speed", "inv", "session"};
	private static final Map<String, int[]> RECTS = new HashMap<>();
	private static final Map<Item, float[]> CD = new HashMap<>();       // предмет -> [прошлый прогресс, тиков на полный, осталось тиков]
	private static final Map<Item, ItemStack> ICONS = new HashMap<>();
	private static String dragId = null;
	private static double dragOx = 0, dragOy = 0;
	private static boolean prevDown = false;
	private static boolean prevRight = false;
	private static boolean handDrag = false;
	private static double handX = 0, handY = 0;

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("crystalaura", "hud"), GlintHud::render);
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof ChatScreen) {
				ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, hx, vy) -> onScroll(mx, my, vy));
			}
		});
	}

	// ---------- раскладка ----------
	private static double[] defLayout(String id) {
		return switch (id) {
			case "watermark" -> new double[]{0.008, 0.012, 1};
			case "coords" -> new double[]{0.008, 0.065, 1};
			case "modules" -> new double[]{0.87, 0.012, 1};
			case "minimap" -> new double[]{0.012, 0.13, 1};
			case "armor" -> new double[]{0.86, 0.55, 1};
			case "items" -> new double[]{0.008, 0.74, 1};
			case "potions" -> new double[]{0.82, 0.32, 1};
			case "target" -> new double[]{0.38, 0.12, 1};
			case "ores" -> new double[]{0.58, 0.6, 1};
			case "keys" -> new double[]{0.45, 0.62, 1};
			case "cps" -> new double[]{0.30, 0.012, 1};
			case "ping" -> new double[]{0.38, 0.012, 1};
			case "speed" -> new double[]{0.46, 0.012, 1};
			case "inv" -> new double[]{0.62, 0.74, 1};
			case "session" -> new double[]{0.008, 0.30, 1};
			default -> new double[]{0.008, 0.52, 1};
		};
	}

	private static double[] layout(String id) {
		return Config.get().hudLayout.computeIfAbsent(id, GlintHud::defLayout);
	}

	private static boolean on(String id, Config c) {
		return switch (id) {
			case "watermark" -> c.hudWatermark;
			case "coords" -> c.hudCoords;
			case "modules" -> c.hudModules;
			case "minimap" -> c.hudMinimap;
			case "armor" -> c.hudArmor;
			case "items" -> c.hudItems;
			case "potions" -> c.hudPotions;
			case "target" -> c.hudTarget;
			case "ores" -> c.xrEnabled;
			case "keys" -> c.hudKeys;
			case "cps" -> c.hudCps;
			case "ping" -> c.hudPing;
			case "speed" -> c.hudSpeed;
			case "inv" -> c.hudInv;
			case "session" -> c.hudSession;
			default -> c.hudCooldowns;
		};
	}

	/** Колёсико над элементом меняет его размер (пока открыт чат). */
	private static boolean onScroll(double mx, double my, double vy) {
		MinecraftClient mcs = MinecraftClient.getInstance();
		Config cs = Config.get();
		if (cs.chEnabled && mcs.getWindow() != null) {
			int W = mcs.getWindow().getScaledWidth(), H = mcs.getWindow().getScaledHeight();
			if (mx >= W * 0.60 && mx < W - 4 && my >= H * 0.45 && my < H - 4) {
				cs.chScale = Math.max(0.5, Math.min(2.5, cs.chScale + (vy > 0 ? 0.05 : -0.05)));
				Config.save();
				return false;
			}
		}
		for (int i = ORDER.length - 1; i >= 0; i--) {
			int[] r = RECTS.get(ORDER[i]);
			if (r == null || !on(ORDER[i], Config.get())) continue;
			if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
				double[] l = layout(ORDER[i]);
				l[2] = Math.max(0.5, Math.min(3.0, l[2] + (vy > 0 ? 0.1 : -0.1)));
				Config.save();
				return false;   // колёсико обработано нами
			}
		}
		return true;
	}

	// ---------- такт: кулдауны и карта ----------
	public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (c.hudEnabled && c.hudCooldowns) trackCooldowns(p);
		if (c.hudEnabled && c.hudMinimap) Minimap.update(mc, p, c.mapRadius);
	}

	private static void track(ClientPlayerEntity p, ItemStack st) {
		if (st.isEmpty()) return;
		Item it = st.getItem();
		float prog = p.getItemCooldownManager().getCooldownProgress(st, 0f);
		float[] e = CD.computeIfAbsent(it, k -> new float[]{0f, 0f, 0f});
		if (prog > 0.001f) {
			if (e[0] > prog + 0.0001f) e[1] = 1f / (e[0] - prog);
			float per = e[1] > 0 ? e[1] : 20f;
			e[2] = prog * per;
		} else {
			e[1] = 0f;
			e[2] = 0f;
		}
		e[0] = prog;
		ICONS.putIfAbsent(it, new ItemStack(it));
	}

	private static void trackCooldowns(ClientPlayerEntity p) {
		for (int i = 0; i < 9; i++) track(p, p.getInventory().getStack(i));
		track(p, p.getOffHandStack());
	}

	// ---------- рисование ----------
	private static void render(DrawContext g, RenderTickCounter tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Config c = Config.get();
		ClientPlayerEntity p = mc.player;
		CrystalAuraClient.frameHitboxes();
		trackClicks(mc);
		if (!c.hudEnabled || p == null || mc.options.hudHidden) return;
		if (mc.currentScreen instanceof ConfigScreen) return;

		TextRenderer tr = mc.textRenderer;
		float time = System.nanoTime() / 1_000_000_000f;
		int W = mc.getWindow().getScaledWidth();
		int H = mc.getWindow().getScaledHeight();

		for (String id : ORDER) {
			if (!on(id, c)) {
				RECTS.remove(id);
				continue;
			}
			double[] l = layout(id);
			int px = (int) (l[0] * W), py = (int) (l[1] * H);
			float s = (float) l[2];
			g.getMatrices().pushMatrix();
			g.getMatrices().translate(px, py);
			g.getMatrices().scale(s, s);
			int[] size = drawElement(id, g, mc, p, tr, c, time);
			g.getMatrices().popMatrix();
			RECTS.put(id, new int[]{px, py, Math.max(8, Math.round(size[0] * s)), Math.max(8, Math.round(size[1] * s))});
		}

		// перетаскивание, пока открыт чат
		if (mc.currentScreen instanceof ChatScreen) {
			double mx = mc.mouse.getX() * W / (double) mc.getWindow().getWidth();
			double my = mc.mouse.getY() * H / (double) mc.getWindow().getHeight();
			boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
			if (down && !prevDown) {
				for (int i = ORDER.length - 1; i >= 0; i--) {
					int[] r = RECTS.get(ORDER[i]);
					if (r == null || !on(ORDER[i], c)) continue;
					if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
						dragId = ORDER[i];
						dragOx = mx - r[0];
						dragOy = my - r[1];
						break;
					}
				}
			}
			if (down && dragId != null) {
				double[] l = layout(dragId);
				l[0] = Math.max(0, Math.min(0.98, (mx - dragOx) / W));
				l[1] = Math.max(0, Math.min(0.98, (my - dragOy) / H));
			}
			if (!down && dragId != null) {
				dragId = null;
				Config.save();
			}
			// Custom Hand: правая нижняя часть экрана - тяни мышью, колёсико - размер, ПКМ - меню руки
			if (c.chEnabled) {
				int hx1 = (int) (W * 0.60), hy1 = (int) (H * 0.45), hx2 = W - 4, hy2 = H - 4;
				boolean inHand = mx >= hx1 && mx < hx2 && my >= hy1 && my < hy2;
				boolean right = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
				if (down && !prevDown && dragId == null && inHand) {
					handDrag = true;
					handX = mx;
					handY = my;
				}
				if (handDrag && down) {
					c.chX += (mx - handX) / W * 1.2;
					c.chY -= (my - handY) / H * 1.2;
					handX = mx;
					handY = my;
				}
				if (!down && handDrag) {
					handDrag = false;
					Config.save();
				}
				if (right && !prevRight && inHand) mc.setScreen(new ConfigScreen(mc.currentScreen, "Custom Hand"));
				prevRight = right;
				int hc = handDrag ? 0xAAFFFFFF : 0x55A98BFF;
				g.fill(hx1, hy1, hx2, hy1 + 1, hc);
				g.fill(hx1, hy2 - 1, hx2, hy2, hc);
				g.fill(hx1, hy1, hx1 + 1, hy2, hc);
				g.fill(hx2 - 1, hy1, hx2, hy2, hc);
				String hh = "Рука: тяни мышью, колёсико - размер, ПКМ - настройки";
				g.drawTextWithShadow(tr, hh, hx1 + 6, hy1 + 5, TXT);
			}
			prevDown = down;
			for (String id : ORDER) {
				int[] r = RECTS.get(id);
				if (r == null || !on(id, c)) continue;
				int col = id.equals(dragId) ? 0xAAFFFFFF : 0x55A98BFF;
				g.fill(r[0] - 2, r[1] - 2, r[0] + r[2] + 2, r[1] - 1, col);
				g.fill(r[0] - 2, r[1] + r[3] + 1, r[0] + r[2] + 2, r[1] + r[3] + 2, col);
				g.fill(r[0] - 2, r[1] - 2, r[0] - 1, r[1] + r[3] + 2, col);
				g.fill(r[0] + r[2] + 1, r[1] - 2, r[0] + r[2] + 2, r[1] + r[3] + 2, col);
			}
			String hint = "Тяни элементы мышью, колёсико - размер";
			g.drawTextWithShadow(tr, hint, (W - tr.getWidth(hint)) / 2, 4, TXT);
		} else {
			prevDown = false;
			dragId = null;
		}
	}

	private static int[] drawElement(String id, DrawContext g, MinecraftClient mc, ClientPlayerEntity p,
									 TextRenderer tr, Config c, float time) {
		return switch (id) {
			case "watermark" -> watermark(g, mc, p, tr, time);
			case "coords" -> coords(g, p, tr);
			case "modules" -> modules(g, tr, c, time);
			case "minimap" -> Minimap.draw(g, mc, p, c.mapRadius, c.mapPlayers);
			case "armor" -> armor(g, p, tr, c);
			case "items" -> items(g, p, tr, c);
			case "potions" -> potions(g, p, tr);
			case "target" -> target(g, mc, p, tr);
			case "ores" -> ores(g, p, tr);
			case "keys" -> keys(g, mc, tr);
			case "cps" -> pill(g, tr, "CPS  " + cpsLeft() + " | " + cpsRight());
			case "ping" -> pill(g, tr, "Ping  " + ping(mc, p) + " ms");
			case "speed" -> pill(g, tr, String.format(java.util.Locale.ROOT, "%.1f b/s", Esp.speedBps));
			case "inv" -> inventory(g, p, tr);
			case "session" -> session(g, mc, tr);
			default -> cooldowns(g, tr);
		};
	}

	private static int[] watermark(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, TextRenderer tr, float time) {
		String a = "Glint";
		String b = "  " + mc.getCurrentFps() + " fps  " + p.getName().getString();
		int bw = tr.getWidth(a) + tr.getWidth(b) + 18;
		Gfx.rrect(g, 0, 0, bw, 16, 6, BG1, BG2);
		Gfx.rrect(g, 0, 3, 3, 10, 1, ACC1, ACC2);
		int accent = Gfx.lerp(ACC1, ACC2, (float) (Math.sin(time * 1.6) * 0.5 + 0.5));
		g.drawTextWithShadow(tr, a, 9, 4, accent);
		g.drawTextWithShadow(tr, b, 9 + tr.getWidth(a), 4, DIM);
		return new int[]{bw, 16};
	}

	private static int[] coords(DrawContext g, ClientPlayerEntity p, TextRenderer tr) {
		String s = "XYZ  " + (int) Math.floor(p.getX()) + "  " + (int) Math.floor(p.getY()) + "  " + (int) Math.floor(p.getZ());
		int cw = tr.getWidth(s) + 14;
		Gfx.rrect(g, 0, 0, cw, 14, 5, BG1, BG2);
		g.drawTextWithShadow(tr, s, 7, 3, TXT);
		return new int[]{cw, 14};
	}

	private static int[] modules(DrawContext g, TextRenderer tr, Config c, float time) {
		List<String> names = new ArrayList<>();
		if (CrystalAuraClient.isAuraEnabled()) names.add("Crystal Aura");
		if (c.kaEnabled) names.add("Kill Aura");
		if (c.shEnabled) names.add("Shield Target");
		if (c.anEnabled) names.add("Anchor Aura");
		if (c.mcEnabled) names.add("Mace Helper");
		if (c.hbEnabled) names.add("Hitboxes");
		if (c.tbEnabled) names.add("Trigger Bot");
		if (c.exEnabled) names.add("Auto EXP");
		if (c.autoTotem) names.add("Auto Totem");
		if (c.ptEnabled) names.add("Pearl Target");
		if (c.autoLeave) names.add("Auto Leave");
		if (c.abEnabled) names.add("Auto Buy");
		if (c.adEnabled) names.add("Auto Duel");
		if (c.skyEnabled) names.add("Sky");
		names.sort(Comparator.comparingInt((String n) -> -tr.getWidth(n)));
		int maxW = 60;
		for (String n : names) maxW = Math.max(maxW, tr.getWidth(n) + 13);
		int y = 0;
		for (int i = 0; i < names.size(); i++) {
			String n = names.get(i);
			int bw = tr.getWidth(n) + 13;
			int x = maxW - bw;
			int col = Gfx.lerp(ACC1, ACC2, (float) (Math.sin(time * 1.5 + i * 0.6) * 0.5 + 0.5));
			Gfx.rrect(g, x, y, bw, 13, 5, BG1, BG2);
			Gfx.rrect(g, x + bw - 3, y + 2, 2, 9, 1, col);
			g.drawTextWithShadow(tr, n, x + 5, y + 3, col);
			y += 15;
		}
		return new int[]{maxW, Math.max(14, y)};
	}

	private static String durText(ItemStack st, int mode) {
		int max = st.getMaxDamage();
		int cur = max - st.getDamage();
		return switch (mode) {
			case 1 -> String.valueOf(cur);
			case 2 -> cur + "/" + max;
			default -> Math.round(100f * cur / max) + "%";
		};
	}

	/** Броня без фона: иконки в ряд и под каждой прочность. */
	private static int[] armor(DrawContext g, ClientPlayerEntity p, TextRenderer tr, Config c) {
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		int x = 0;
		for (EquipmentSlot sl : slots) {
			ItemStack st = p.getEquippedStack(sl);
			String txt;
			int col;
			if (st.isEmpty()) {
				txt = "-";
				col = DIM;
			} else if (st.isDamageable() && st.getMaxDamage() > 0) {
				txt = durText(st, c.hudArmorMode);
				col = Gfx.lerp(0xFFFF4D5A, 0xFF59E3A5, (float) (st.getMaxDamage() - st.getDamage()) / st.getMaxDamage());
			} else {
				txt = "ok";
				col = DIM;
			}
			int cw = Math.max(20, tr.getWidth(txt) + 4);
			if (!st.isEmpty()) g.drawItem(st, x + (cw - 16) / 2, 0);
			g.drawTextWithShadow(tr, txt, x + (cw - tr.getWidth(txt)) / 2, 18, col);
			x += cw + 2;
		}
		return new int[]{Math.max(20, x), 28};
	}

	private static int count(ClientPlayerEntity p, Item item) {
		int n = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (st.isOf(item)) n += st.getCount();
		}
		ItemStack off = p.getOffHandStack();
		if (off.isOf(item)) n += off.getCount();
		return n;
	}

	private static ItemStack bestSword(ClientPlayerEntity p) {
		ItemStack main = p.getMainHandStack();
		if (isSword(main)) return main;
		for (int i = 0; i < 36; i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (isSword(st)) return st;
		}
		return ItemStack.EMPTY;
	}

	private static boolean isSword(ItemStack s) {
		return !s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().endsWith("_sword");
	}

	/** Меч, еда, перлы, тотемы, пузырьки: иконка и число под ней (без фона). */
	private static int[] items(DrawContext g, ClientPlayerEntity p, TextRenderer tr, Config c) {
		int x = 0;
		if (c.hudItemSword) {
			ItemStack sw = bestSword(p);
			if (!sw.isEmpty()) {
				String t = sw.isDamageable() ? durText(sw, c.hudArmorMode) : "ok";
				int cw = Math.max(22, tr.getWidth(t) + 4);
				g.drawItem(sw, x + (cw - 16) / 2, 0);
				g.drawTextWithShadow(tr, t, x + (cw - tr.getWidth(t)) / 2, 18, DIM);
				x += cw + 2;
			}
		}
		Item[] list = {
				c.hudItemFood ? Items.GOLDEN_APPLE : null,
				c.hudItemFood ? Items.ENCHANTED_GOLDEN_APPLE : null,
				c.hudItemPearl ? Items.ENDER_PEARL : null,
				c.hudItemTotem ? Items.TOTEM_OF_UNDYING : null,
				c.hudItemExp ? Items.EXPERIENCE_BOTTLE : null
		};
		for (Item it : list) {
			if (it == null) continue;
			int n = count(p, it);
			if (it == Items.ENCHANTED_GOLDEN_APPLE && n == 0) continue;
			ICONS.putIfAbsent(it, new ItemStack(it));
			String t = String.valueOf(n);
			int cw = Math.max(20, tr.getWidth(t) + 4);
			g.drawItem(ICONS.get(it), x + (cw - 16) / 2, 0);
			g.drawTextWithShadow(tr, t, x + (cw - tr.getWidth(t)) / 2, 18, n == 0 ? 0xFFFF6B7A : TXT);
			x += cw + 2;
		}
		return new int[]{Math.max(20, x), 28};
	}

	private static String roman(int n) {
		return switch (n) {
			case 1 -> "";
			case 2 -> " II";
			case 3 -> " III";
			case 4 -> " IV";
			case 5 -> " V";
			default -> " " + n;
		};
	}

	private static void handLine(DrawContext g, TextRenderer tr, ItemStack st, String label, int x, int y) {
		g.drawTextWithShadow(tr, label, x, y + 4, DIM);
		int ix = x + 30;
		if (st.isEmpty()) {
			g.drawTextWithShadow(tr, "пусто", ix, y + 4, DIM);
			return;
		}
		g.drawItem(st, ix, y);
		String name = st.getName().getString();
		if (name.length() > 16) name = name.substring(0, 15) + "…";
		if (st.getCount() > 1) name += " x" + st.getCount();
		g.drawTextWithShadow(tr, name, ix + 20, y + 4, TXT);
	}

	/** Что делает игрок: что держит в руках, сколько HP, ест, пьёт, заряжает. */
	private static int[] target(DrawContext g, MinecraftClient mc, ClientPlayerEntity p, TextRenderer tr) {
		PlayerEntity t = null;
		if (mc.targetedEntity instanceof PlayerEntity pe && pe != p) {
			t = pe;
		} else {
			double bd = 24;
			for (PlayerEntity pl : mc.world.getPlayers()) {
				if (pl == p || !pl.isAlive() || pl.isSpectator()) continue;
				double d = p.distanceTo(pl);
				if (d < bd) {
					bd = d;
					t = pl;
				}
			}
		}
		int w = 190;
		if (t == null) {
			Gfx.rrect(g, 0, 0, 110, 16, 6, BG1, BG2);
			g.drawTextWithShadow(tr, "Цель: нет", 8, 4, DIM);
			return new int[]{110, 16};
		}
		float hp = t.getHealth(), max = Math.max(1f, t.getMaxHealth());
		float ab = t.getAbsorptionAmount();
		float frac = Math.max(0f, Math.min(1f, hp / max));
		int hcol = Gfx.lerp(0xFFFF4D5A, 0xFF59E3A5, frac);
		Gfx.rrect(g, 0, 0, w, 84, 9, BG1, BG2);
		g.drawTextWithShadow(tr, t.getName().getString(), 8, 6, TXT);
		String hs = String.format(java.util.Locale.ROOT, "%.1f / %.0f", hp, max) + (ab > 0 ? "  +" + (int) ab : "");
		g.drawTextWithShadow(tr, hs, w - 8 - tr.getWidth(hs), 6, hcol);
		Gfx.rrect(g, 8, 18, w - 16, 4, 2, 0x66000000);
		Gfx.rrect(g, 8, 18, Math.max(2, (int) ((w - 16) * frac)), 4, 2, hcol);
		handLine(g, tr, t.getMainHandStack(), "Правая", 8, 26);
		handLine(g, tr, t.getOffHandStack(), "Левая", 8, 46);

		String act;
		if (t.isUsingItem()) {
			ItemStack ua = t.getActiveItem();
			String what = ua.getName().getString();
			String an = ua.getUseAction().name();
			act = switch (an) {
				case "EAT" -> "Ест: " + what;
				case "DRINK" -> "Пьёт: " + what;
				case "BLOCK" -> "Держит щит";
				case "BOW" -> "Натягивает лук";
				case "CROSSBOW" -> "Заряжает арбалет";
				case "SPEAR" -> "Бросает трезубец";
				default -> "Использует: " + what;
			};
			act += String.format(java.util.Locale.ROOT, "  %.1fс", t.getItemUseTimeLeft() / 20f);
		} else if (t.isGliding()) {
			act = "Летит на элитре";
		} else if (t.isSprinting()) {
			act = "Бежит";
		} else if (t.isSneaking()) {
			act = "Присел";
		} else {
			act = "Стоит";
		}
		Gfx.rrect(g, 8, 66, w - 16, 14, 6, 0x33FFFFFF);
		g.drawTextWithShadow(tr, act, 14, 69, 0xFFFFD84A);
		return new int[]{w, 84};
	}

	// --- CPS ---
	private static final java.util.ArrayDeque<Long> LEFT = new java.util.ArrayDeque<>();
	private static final java.util.ArrayDeque<Long> RIGHT = new java.util.ArrayDeque<>();
	private static boolean pl = false, pr = false;

	private static void trackClicks(MinecraftClient mc) {
		boolean l = mc.options.attackKey.isPressed(), r = mc.options.useKey.isPressed();
		long now = System.currentTimeMillis();
		if (l && !pl) LEFT.add(now);
		if (r && !pr) RIGHT.add(now);
		pl = l;
		pr = r;
		while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) LEFT.pollFirst();
		while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) RIGHT.pollFirst();
	}

	private static int cpsLeft() {
		return LEFT.size();
	}

	private static int cpsRight() {
		return RIGHT.size();
	}

	private static int ping(MinecraftClient mc, ClientPlayerEntity p) {
		var nh = mc.getNetworkHandler();
		if (nh == null) return -1;
		var e = nh.getPlayerListEntry(p.getUuid());
		return e == null ? -1 : e.getLatency();
	}

	private static int[] pill(DrawContext g, TextRenderer tr, String text) {
		int w = tr.getWidth(text) + 14;
		Gfx.rrect(g, 0, 0, w, 14, 5, BG1, BG2);
		g.drawTextWithShadow(tr, text, 7, 3, TXT);
		return new int[]{w, 14};
	}

	private static void keyBox(DrawContext g, TextRenderer tr, String label, int x, int y, int w, int h2, boolean down) {
		Gfx.rrect(g, x, y, w, h2, 5, down ? ACC1 : BG1, down ? ACC2 : BG2);
		g.drawTextWithShadow(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h2 - 8) / 2, down ? 0xFFFFFFFF : DIM);
	}

	private static int[] keys(DrawContext g, MinecraftClient mc, TextRenderer tr) {
		var o = mc.options;
		keyBox(g, tr, "W", 23, 0, 21, 21, o.forwardKey.isPressed());
		keyBox(g, tr, "A", 0, 23, 21, 21, o.leftKey.isPressed());
		keyBox(g, tr, "S", 23, 23, 21, 21, o.backKey.isPressed());
		keyBox(g, tr, "D", 46, 23, 21, 21, o.rightKey.isPressed());
		keyBox(g, tr, "----", 0, 46, 67, 14, o.jumpKey.isPressed());
		keyBox(g, tr, "LMB " + cpsLeft(), 0, 62, 33, 16, o.attackKey.isPressed());
		keyBox(g, tr, "RMB " + cpsRight(), 34, 62, 33, 16, o.useKey.isPressed());
		return new int[]{67, 78};
	}

	private static int[] inventory(DrawContext g, ClientPlayerEntity p, TextRenderer tr) {
		int w = 9 * 18 + 8, hgt = 3 * 18 + 8;
		Gfx.rrect(g, 0, 0, w, hgt, 7, BG1, BG2);
		for (int i = 0; i < 27; i++) {
			ItemStack st = p.getInventory().getStack(9 + i);
			if (st.isEmpty()) continue;
			int x = 4 + (i % 9) * 18 + 1, y = 4 + (i / 9) * 18 + 1;
			g.drawItem(st, x, y);
			g.drawStackOverlay(tr, st, x, y);
		}
		return new int[]{w, hgt};
	}

	private static int[] session(DrawContext g, MinecraftClient mc, TextRenderer tr) {
		long sec = (System.currentTimeMillis() - Esp.SESSION_START) / 1000;
		String[] rows = {
				String.format("Время  %d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60),
				String.format(java.util.Locale.ROOT, "Пройдено  %.0f м", Esp.distance),
				"FPS  " + mc.getCurrentFps()};
		int w = 130;
		Gfx.rrect(g, 0, 0, w, 14 + rows.length * 12, 7, BG1, BG2);
		g.drawTextWithShadow(tr, "Сессия", 8, 4, ACC1);
		for (int i = 0; i < rows.length; i++) g.drawTextWithShadow(tr, rows[i], 8, 16 + i * 12, TXT);
		return new int[]{w, 14 + rows.length * 12};
	}

	private static int[] ores(DrawContext g, ClientPlayerEntity p, TextRenderer tr) {
		var list = OreRadar.nearest();
		String title = "X-Ray радар";
		int w = Math.max(120, tr.getWidth(title) + 14);
		for (var h2 : list) w = Math.max(w, tr.getWidth(h2.name() + "  " + Math.round(h2.dist()) + "м") + 14);
		Gfx.rrect(g, 0, 0, w, 16, 6, BG1, BG2);
		g.drawTextWithShadow(tr, title, 7, 4, ACC1);
		if (list.isEmpty()) {
			g.drawTextWithShadow(tr, "ничего рядом", 7, 20, DIM);
			return new int[]{w, 32};
		}
		int y = 18;
		for (var h2 : list) {
			String row = h2.name() + "  " + Math.round(h2.dist()) + "м";
			g.drawTextWithShadow(tr, row, 7, y, TXT);
			y += 12;
		}
		return new int[]{w, y + 2};
	}

	/** Активные зелья/эффекты со временем. */
	private static int[] potions(DrawContext g, ClientPlayerEntity p, TextRenderer tr) {
		List<StatusEffectInstance> list = new ArrayList<>(p.getStatusEffects());
		if (list.isEmpty()) {
			String s = "Нет эффектов";
			int w = tr.getWidth(s) + 12;
			Gfx.rrect(g, 0, 0, w, 14, 5, BG1, BG2);
			g.drawTextWithShadow(tr, s, 6, 3, DIM);
			return new int[]{w, 14};
		}
		int maxW = 40, y = 0;
		List<String> rows = new ArrayList<>();
		for (StatusEffectInstance e : list) {
			String name = e.getEffectType().value().getName().getString() + roman(e.getAmplifier() + 1);
			int sec = e.isInfinite() ? -1 : e.getDuration() / 20;
			String time = sec < 0 ? "inf" : (sec / 60) + ":" + String.format("%02d", sec % 60);
			String row = name + "  " + time;
			rows.add(row);
			maxW = Math.max(maxW, tr.getWidth(row) + 20);
		}
		for (int i = 0; i < list.size(); i++) {
			int col = 0xFF000000 | list.get(i).getEffectType().value().getColor();
			Gfx.rrect(g, 0, y, maxW, 14, 5, BG1, BG2);
			Gfx.rrect(g, 5, y + 5, 4, 4, 2, col);
			g.drawTextWithShadow(tr, rows.get(i), 13, y + 3, TXT);
			y += 16;
		}
		return new int[]{maxW, y};
	}

	/** Кулдауны предметов из хотбара и левой руки: иконка, полоска, оставшееся время. */
	private static int[] cooldowns(DrawContext g, TextRenderer tr) {
		int y = 0, maxW = 70;
		for (Map.Entry<Item, float[]> en : CD.entrySet()) {
			float[] e = en.getValue();
			if (e[2] <= 0.01f) continue;
			ItemStack icon = ICONS.get(en.getKey());
			if (icon == null) continue;
			String t = String.format(java.util.Locale.ROOT, "%.1fs", e[2] / 20f);
			Gfx.rrect(g, 0, y, 78, 20, 7, BG1, BG2);
			g.drawItem(icon, 2, y + 2);
			g.drawTextWithShadow(tr, t, 22, y + 3, TXT);
			float frac = Math.min(1f, e[0]);
			Gfx.rrect(g, 22, y + 14, 50, 3, 1, 0x66000000);
			Gfx.rrect(g, 22, y + 14, Math.max(2, (int) (50 * frac)), 3, 1, ACC1, ACC2);
			y += 22;
		}
		return new int[]{maxW, Math.max(14, y)};
	}
}
