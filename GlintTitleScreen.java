package crystalaura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Главное меню Glint: новогодний фон, скруглённые кнопки, аккаунты, меню клиента. */
public class GlintTitleScreen extends Screen {

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private static class Btn {
		Supplier<String> label;
		Runnable action;
		float hov;
	}

	private final List<Btn> buttons = new ArrayList<>();
	private final long start = System.nanoTime();
	private long last = System.nanoTime();
	private boolean prevL = true;
	private float[] fx, fy, fv, fp;

	public GlintTitleScreen() {
		super(Text.literal("Glint"));
	}

	private void add(Supplier<String> label, Runnable action) {
		Btn b = new Btn();
		b.label = label;
		b.action = action;
		buttons.add(b);
	}

	@Override
	protected void init() {
		buttons.clear();
		MinecraftClient mc = this.client;
		add(() -> "Одиночная игра", () -> mc.setScreen(new SelectWorldScreen(this)));
		add(() -> "Сетевая игра", () -> mc.setScreen(new MultiplayerScreen(this)));
		add(() -> "Настройки Minecraft", () -> mc.setScreen(new OptionsScreen(this, mc.options)));
		add(() -> "Аккаунт: " + AccountManager.current(), () -> mc.setScreen(new AccountScreen(this)));
		add(() -> "Меню клиента", () -> mc.setScreen(new ConfigScreen(this)));
		add(() -> "Фон: " + TitleScenes.NAMES[Config.get().titleBg % 3], () -> {
			Config c = Config.get();
			c.titleBg = (c.titleBg + 1) % 3;
			Config.save();
		});
		add(() -> "Выход", mc::scheduleStop);

		fx = new float[110];
		fy = new float[110];
		fv = new float[110];
		fp = new float[110];
		for (int i = 0; i < fx.length; i++) {
			fx[i] = (float) (Math.random() * this.width);
			fy[i] = (float) (Math.random() * this.height);
			fv[i] = 0.3f + (float) Math.random() * 0.9f;
			fp[i] = (float) (Math.random() * 6);
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		float t = (now - start) / 1_000_000_000f;
		var tr = this.textRenderer;

		TitleScenes.draw(g, this.width, this.height, Config.get().titleBg, t);
		// затемнение слева, чтобы кнопки читались
		for (int x = 0; x < 260; x += 4) {
			float a = 0.70f * (1f - x / 260f);
			g.fill(x, 0, x + 4, this.height, Gfx.alpha(0xFF0A0C26, a));
		}

		// снег
		for (int i = 0; i < fx.length; i++) {
			fy[i] += fv[i];
			fx[i] += (float) Math.sin(t * 0.8 + fp[i]) * 0.3f;
			if (fy[i] > this.height + 4) {
				fy[i] = -4;
				fx[i] = (float) (Math.random() * this.width);
			}
			int s = fv[i] > 0.8f ? 2 : 1;
			g.fill((int) fx[i], (int) fy[i], (int) fx[i] + s, (int) fy[i] + s, 0xCCFFFFFF);
		}

		// панель с кнопками
		int bw = 170, bh = 22, gap = 6;
		int px = 24;
		int total = buttons.size() * (bh + gap) + 44;
		int py = Math.max(10, (this.height - total) / 2);
		Gfx.rrect(g, px - 10, py - 8, bw + 20, total + 6, 12, 0xB0141838, 0xB01C1236);
		Gfx.rrect(g, px - 10, py - 8, bw + 20, 3, 1, ACC1, ACC2);
		g.drawTextWithShadow(tr, "G L I N T", px + 4, py + 6, Gfx.lerp(ACC1, ACC2, (float) (Math.sin(t * 1.5) * 0.5 + 0.5)));
		g.drawTextWithShadow(tr, "client", px + 4 + tr.getWidth("G L I N T  "), py + 6, DIM);

		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		int y = py + 26;
		for (Btn b : buttons) {
			boolean hov = mx >= px && mx < px + bw && my >= y && my < y + bh;
			b.hov += ((hov ? 1f : 0f) - b.hov) * Math.min(1f, dt * 14f);
			int c1 = Gfx.lerp(0xFF262B52, ACC1, b.hov);
			int c2 = Gfx.lerp(0xFF2A1F52, ACC2, b.hov);
			Gfx.rrect(g, px, y, bw, bh, 8, c1, c2);
			String label = b.label.get();
			g.drawTextWithShadow(tr, label, px + (bw - tr.getWidth(label)) / 2, y + 7, Gfx.lerp(DIM, TXT, 0.4f + 0.6f * b.hov));
			if (hov && click) {
				b.action.run();
				break;
			}
			y += bh + gap;
		}

		g.drawTextWithShadow(tr, "Правый Shift в игре - меню функций", 12, this.height - 14, 0x99FFFFFF);
	}
}
