package crystalaura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Авто-бай: открывает аукцион, быстро обновляет и покупает предметы не дороже заданной цены. */
public class AutoBuy {

	private enum S { OPENING, BROWSING, WAIT_CONFIRM }

	private static final Pattern NUM = Pattern.compile("(\\d[\\d\\s.,']*)\\s*(?:(млн|тыс|k|к|m|м)(?![\\p{L}]))?", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

	private S state = S.OPENING;
	private boolean running = false;
	private int timer = 0;
	private int waitTicks = 0;

	/** Разбор числа: 5000, 1 500, 2k, 1.5m, 3 млн ... Возвращает -1, если числа нет. */
	static double parseNumber(String text) {
		if (text == null) return -1;
		text = text.replace('\u00A0', ' ').replace('\u202F', ' ').replace('\u2009', ' ').replace('\u2007', ' ');
		Matcher m = NUM.matcher(text);
		if (!m.find()) return -1;
		String n = m.group(1).replaceAll("[\\s']", "").replaceAll("[.,]+$", "");
		try {
			if (n.matches("\\d{1,3}([.,]\\d{3})+")) n = n.replaceAll("[.,]", "");
			else n = n.replace(',', '.');
			double v = Double.parseDouble(n);
			String suf = m.group(2);
			if (suf != null) {
				String s = suf.toLowerCase();
				if (s.equals("k") || s.equals("к") || s.equals("тыс")) v *= 1_000;
				else v *= 1_000_000;
			}
			return v;
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** Цена лота из описания: "Цена: 3 750" (весь лот) или "Цена за 1 ед.: 1 875" (штука). */
	private static double priceOf(ItemStack st, boolean perUnit) {
		LoreComponent lore = st.get(DataComponentTypes.LORE);
		if (lore == null) return -1;
		double total = -1, unit = -1;
		for (Text t : lore.lines()) {
			String s = t.getString();
			String ls = s.toLowerCase();
			boolean isPrice = ls.contains("цена") || ls.contains("price") || ls.contains("стоим")
					|| ls.contains("cost") || ls.contains("$");
			if (!isPrice) continue;
			double v = parseNumber(s);
			if (v < 0) continue;
			boolean isUnit = ls.contains("за 1") || ls.contains("за ед") || ls.contains("за шт")
					|| ls.contains("per unit") || ls.contains("each");
			if (isUnit) {
				if (unit < 0) unit = v;
			} else if (total < 0) {
				total = v;
			}
		}
		if (perUnit) return unit >= 0 ? unit : total;
		return total >= 0 ? total : unit;
	}

	private static boolean matchesFilter(ItemStack st, String filter) {
		if (filter == null || filter.isBlank()) return true;
		String name = st.getName().getString().toLowerCase();
		String id = Registries.ITEM.getId(st.getItem()).getPath().toLowerCase();
		for (String part : filter.split(",")) {
			String f = part.trim().toLowerCase();
			if (f.isEmpty()) continue;
			if (name.contains(f) || id.contains(f)) return true;
		}
		return false;
	}

	static int containerSize(ScreenHandler sh) {
		return Math.max(0, sh.slots.size() - 36);
	}

	static int findConfirm(ScreenHandler sh) {
		int cs = containerSize(sh);
		for (int i = 0; i < cs; i++) {
			ItemStack st = sh.slots.get(i).getStack();
			if (st.isEmpty()) continue;
			String n = st.getName().getString().toLowerCase();
			if (n.contains("подтвер") || n.contains("confirm") || n.contains("купить") || n.contains("buy")) return i;
		}
		for (int i = 0; i < cs; i++) {
			ItemStack st = sh.slots.get(i).getStack();
			if (st.isEmpty()) continue;
			String id = Registries.ITEM.getId(st.getItem()).getPath();
			if (id.contains("lime_stained_glass_pane") || id.contains("green_stained_glass_pane")
					|| id.contains("lime_wool") || id.contains("green_wool")
					|| id.contains("lime_concrete") || id.contains("green_concrete")
					|| id.equals("emerald_block")) return i;
		}
		return -1;
	}

	private static void click(MinecraftClient mc, ClientPlayerEntity p, ScreenHandler sh, int slot) {
		mc.interactionManager.clickSlot(sh.syncId, slot, 0, SlotActionType.PICKUP, p);
	}

	public void stop(MinecraftClient mc, ClientPlayerEntity p) {
		running = false;
		Screen scr = mc.currentScreen;
		if (scr instanceof HandledScreen<?> && !(scr instanceof InventoryScreen)) {
			p.closeHandledScreen();
		}
	}

	public void tick(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!c.abEnabled) {
			running = false;
			return;
		}
		if (!running) {
			running = true;
			state = S.OPENING;
			timer = 0;
			waitTicks = 0;
			if (parseNumber(c.abMaxPrice) <= 0) {
				p.sendMessage(Text.literal("§eАвто-бай: укажи макс. цену в настройках"), true);
			} else {
				p.sendMessage(Text.literal("Авто-бай: §aВКЛ §7(Правый Shift - выкл)"), true);
			}
		}
		if (timer > 0) {
			timer--;
			return;
		}

		Screen scr = mc.currentScreen;
		boolean container = scr instanceof HandledScreen<?> && !(scr instanceof InventoryScreen);

		if (state == S.OPENING) {
			if (container) {
				state = S.BROWSING;
				waitTicks = 0;
				return;
			}
			if (scr != null) return;
			if (waitTicks > 0) {
				waitTicks--;
				return;
			}
			String cmd = c.abCommand == null ? "ah" : c.abCommand.trim().replaceFirst("^/", "");
			if (!cmd.isEmpty()) p.networkHandler.sendChatCommand(cmd);
			waitTicks = 30; // если окно не открылось за 1.5 сек, шлём команду заново
			return;
		}

		if (!container) {
			// выкинуло с аукциона - заходим заново
			if (state == S.WAIT_CONFIRM && waitTicks++ < 20) return;
			state = S.OPENING;
			waitTicks = 0;
			return;
		}

		ScreenHandler sh = ((HandledScreen<?>) scr).getScreenHandler();
		int cs = containerSize(sh);

		if (state == S.BROWSING) {
			// предметы приходят от сервера не мгновенно - ждём, пока окно заполнится
			boolean loaded = false;
			for (int i = 0; i < cs; i++) {
				if (!sh.slots.get(i).getStack().isEmpty()) {
					loaded = true;
					break;
				}
			}
			if (!loaded && ++waitTicks < 15) return;

			double max = parseNumber(c.abMaxPrice);
			int best = -1;
			double bestPrice = Double.MAX_VALUE;
			int priced = 0;
			double minSeen = Double.MAX_VALUE;
			for (int i = 0; i < cs; i++) {
				ItemStack st = sh.slots.get(i).getStack();
				if (st.isEmpty()) continue;
				double price = priceOf(st, c.abPerUnit);
				if (price < 0) continue;
				priced++;
				if (price < minSeen) minSeen = price;
				if (max <= 0 || price > max) continue;
				if (!matchesFilter(st, c.abFilter)) continue;
				if (price < bestPrice) {
					bestPrice = price;
					best = i;
				}
			}
			p.sendMessage(Text.literal("Авто-бай: лотов с ценой " + priced
					+ ", мин. " + (priced > 0 ? String.valueOf((long) minSeen) : "-")
					+ ", лимит " + (long) max), true);
			if (best >= 0) {
				click(mc, p, sh, best);
				state = S.WAIT_CONFIRM;
				waitTicks = 0;
				return;
			}
			// обновление
			if (c.abRefreshSlot >= 0 && c.abRefreshSlot < cs) {
				click(mc, p, sh, c.abRefreshSlot);
			} else {
				p.closeHandledScreen();
				state = S.OPENING;
				waitTicks = 0;
			}
			timer = Math.max(0, c.abInterval);
			return;
		}

		// WAIT_CONFIRM
		waitTicks++;
		if (waitTicks < 3) return;
		int slot = c.abConfirmSlot >= 0 ? c.abConfirmSlot : findConfirm(sh);
		if (slot >= 0 && slot < cs) {
			click(mc, p, sh, slot);
			state = S.OPENING;
			waitTicks = 0;
			timer = 10;
			p.sendMessage(Text.literal("§aАвто-бай: покупка отправлена"), true);
		} else if (waitTicks > 20) {
			state = S.BROWSING; // подтверждения нет (или купилось сразу)
			waitTicks = 0;
		}
	}
}
