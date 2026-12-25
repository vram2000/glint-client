package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Смена офлайн-аккаунта без перезапуска игры. */
public class AccountScreen extends Screen {

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private final Screen parent;
	private TextFieldWidget field;
	private boolean prevL = true;
	private String msg = "";
	private long msgUntil = 0;

	public AccountScreen(Screen parent) {
		super(Text.literal("Аккаунты"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		field = new TextFieldWidget(this.textRenderer, this.width / 2 - 120, this.height / 2 + 62, 150, 20, Text.literal("Ник"));
		field.setMaxLength(16);
		field.setPlaceholder(Text.literal("Новый ник"));
		addSelectableChild(field);
		setInitialFocus(field);
	}

	private void say(String s) {
		msg = s;
		msgUntil = System.currentTimeMillis() + 3500;
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		var tr = this.textRenderer;
		Gfx.rrect(g, 0, 0, this.width, this.height, 0, 0xC00C0E26, 0xC02A1250);

		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		Config c = Config.get();
		List<String> list = c.accounts;
		int pw = 300;
		int rows = Math.min(list.size(), 6);
		int ph = 120 + rows * 24 + 30;
		int px = (this.width - pw) / 2;
		int py = Math.max(8, (this.height - ph) / 2);

		Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 11, ACC1, ACC2);
		Gfx.rrect(g, px, py, pw, ph, 10, 0xFF161A38, 0xFF1D1238);
		g.drawTextWithShadow(tr, "Аккаунты", px + 14, py + 12, TXT);
		String cur = "Сейчас: " + AccountManager.current();
		g.drawTextWithShadow(tr, cur, px + pw - 14 - tr.getWidth(cur), py + 12, ACC1);
		Gfx.rrect(g, px + 12, py + 28, pw - 24, 2, 1, ACC1, ACC2);

		int y = py + 38;
		if (list.isEmpty()) {
			g.drawTextWithShadow(tr, "Пока нет сохранённых аккаунтов. Добавь ник ниже.", px + 14, y + 4, DIM);
			y += 24;
		}
		for (int i = 0; i < rows; i++) {
			String nick = list.get(i);
			boolean hov = mx >= px + 10 && mx < px + pw - 40 && my >= y && my < y + 20;
			boolean hovDel = mx >= px + pw - 36 && mx < px + pw - 10 && my >= y && my < y + 20;
			boolean active = nick.equals(AccountManager.current());
			Gfx.rrect(g, px + 10, y, pw - 52, 20, 7, active ? Gfx.alpha(ACC1, 0.45f) : (hov ? 0x55A98BFF : 0x33FFFFFF),
					active ? Gfx.alpha(ACC2, 0.45f) : (hov ? 0x55A98BFF : 0x33FFFFFF));
			g.drawTextWithShadow(tr, nick + (active ? "   (активный)" : ""), px + 18, y + 6, active ? TXT : DIM);
			Gfx.rrect(g, px + pw - 36, y, 26, 20, 7, hovDel ? 0xFFB03A55 : 0x44FF4D6A);
			g.drawTextWithShadow(tr, "x", px + pw - 26, y + 6, TXT);
			if (click && hov) {
				if (this.client.world != null) {
					// в мире/на сервере: игра перезапустится через лаунчер с другим ником
					if (AccountManager.requestRestart(nick)) say("Перезапуск игры с ником " + nick + "...");
					else if (AccountManager.switchTo(nick)) say("Аккаунт сменён на " + nick + ". Перезайди на сервер");
					else say("Не удалось сменить аккаунт");
				} else if (AccountManager.switchTo(nick)) {
					say("Вы вошли как " + nick);
				} else {
					say("Не удалось сменить аккаунт");
				}
			}
			if (click && hovDel) {
				list.remove(i);
				Config.save();
				break;
			}
			y += 24;
		}

		// добавление
		int fy = py + ph - 58;
		field.setY(fy);
		field.setX(px + 12);
		field.setWidth(pw - 24 - 96);
		field.render(g, mx, my, delta);
		boolean hovAdd = mx >= px + pw - 104 && mx < px + pw - 12 && my >= fy && my < fy + 20;
		Gfx.rrect(g, px + pw - 104, fy, 92, 20, 8, hovAdd ? ACC1 : 0xFF3A4A9A, hovAdd ? ACC2 : 0xFF4B2E8A);
		g.drawTextWithShadow(tr, "Добавить", px + pw - 104 + (92 - tr.getWidth("Добавить")) / 2, fy + 6, TXT);
		if (click && hovAdd) {
			String nick = field.getText().trim();
			if (!AccountManager.valid(nick)) say("Ник: 3-16 символов, буквы, цифры и _");
			else if (list.contains(nick)) say("Такой ник уже есть");
			else {
				list.add(nick);
				Config.save();
				field.setText("");
				say("Добавлен " + nick + " (нажми на него, чтобы войти)");
			}
		}

		boolean hovBack = mx >= px + pw / 2 - 50 && mx < px + pw / 2 + 50 && my >= py + ph - 28 && my < py + ph - 8;
		Gfx.rrect(g, px + pw / 2 - 50, py + ph - 28, 100, 20, 8, hovBack ? 0xFF4F5A9A : 0xFF2E3466);
		g.drawTextWithShadow(tr, "Назад", px + pw / 2 - tr.getWidth("Назад") / 2, py + ph - 22, TXT);
		if (click && hovBack) this.close();

		if (System.currentTimeMillis() < msgUntil) {
			g.drawTextWithShadow(tr, msg, (this.width - tr.getWidth(msg)) / 2, py - 14, TXT);
		}
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}
}
