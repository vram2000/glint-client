package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Hub (Ctrl+Tab): быстрый доступ к друзьям, аккаунтам, конфигам, макросам, ИИ-чату и ссылкам. */
public class HubScreen extends Screen {
	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private final Screen parent;
	private boolean prevL = true;
	private final float[] hov = new float[9];
	private long last = System.nanoTime();

	private static final String[][] TILES = {
			{"Меню функций", "все модули"}, {"Друзья", "не бить"}, {"Аккаунты", "смена ника"},
			{"Конфиги", "профили"}, {"Макросы", "клавиша - команда"}, {"ИИ-чат", "свой ключ API"},
			{"Браузер", "ссылки"}, {"Авто-бай", "аукцион"}, {"Авто-дуэль", "настройки"}};

	public HubScreen(Screen parent) {
		super(Text.literal("Hub"));
		this.parent = parent;
	}

	private void openTile(int i) {
		switch (i) {
			case 0 -> this.client.setScreen(new ConfigScreen(this));
			case 1 -> this.client.setScreen(new FriendsScreen(this));
			case 2 -> this.client.setScreen(new AccountScreen(this));
			case 3 -> this.client.setScreen(new CfgScreen(this));
			case 4 -> this.client.setScreen(new MacroScreen(this));
			case 5 -> this.client.setScreen(new AiChatScreen(this));
			case 6 -> this.client.setScreen(new BrowserScreen(this));
			case 7 -> this.client.setScreen(new BuyScreen(this));
			default -> this.client.setScreen(new DuelScreen(this));
		}
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		var tr = this.textRenderer;
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		Gfx.rrect(g, 0, 0, this.width, this.height, 0, 0xC00C0E26, 0xC02A1250);

		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		int tw = 128, th = 52, gap = 8;
		int pw = 3 * tw + 2 * gap + 28, ph = 3 * th + 2 * gap + 70;
		int px = (this.width - pw) / 2, py = Math.max(8, (this.height - ph) / 2);
		Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 12, ACC1, ACC2);
		Gfx.rrect(g, px, py, pw, ph, 11, 0xFF161A38, 0xFF1D1238);
		g.drawTextWithShadow(tr, "Glint Hub", px + 14, py + 12, TXT);
		String hint = "Ctrl+Tab  |  Esc - закрыть";
		g.drawTextWithShadow(tr, hint, px + pw - 14 - tr.getWidth(hint), py + 12, DIM);
		Gfx.rrect(g, px + 12, py + 28, pw - 24, 2, 1, ACC1, ACC2);

		for (int i = 0; i < 9; i++) {
			int tx = px + 14 + (i % 3) * (tw + gap), ty = py + 40 + (i / 3) * (th + gap);
			boolean over = mx >= tx && mx < tx + tw && my >= ty && my < ty + th;
			hov[i] += ((over ? 1f : 0f) - hov[i]) * Math.min(1f, dt * 14f);
			Gfx.rrect(g, tx, ty, tw, th, 9, Gfx.lerp(0xFF262B52, ACC1, hov[i] * 0.85f), Gfx.lerp(0xFF2A1F52, ACC2, hov[i] * 0.85f));
			g.drawTextWithShadow(tr, TILES[i][0], tx + 10, ty + 12, TXT);
			g.drawTextWithShadow(tr, TILES[i][1], tx + 10, ty + 28, Gfx.lerp(DIM, TXT, hov[i]));
			if (click && over) {
				openTile(i);
				return;
			}
		}
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}
}
