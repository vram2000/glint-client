package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Конфиги: у каждого игрока свои профили настроек (сохранить, загрузить, удалить). */
public class CfgScreen extends Screen {

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private final Screen parent;
	private TextFieldWidget field;
	private boolean prevL = true;
	private String msg = "";
	private long msgUntil = 0;

	public CfgScreen(Screen parent) {
		super(Text.literal("Конфиги"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		field = new TextFieldWidget(this.textRenderer, this.width / 2 - 100, this.height / 2, 150, 20, Text.literal("Имя"));
		field.setMaxLength(24);
		field.setPlaceholder(Text.literal("Название конфига"));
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

		List<String> list = Config.listProfiles();
		int rows = Math.min(list.size(), 7);
		int pw = 320;
		int ph = 120 + Math.max(1, rows) * 24 + 20;
		int px = (this.width - pw) / 2;
		int py = Math.max(8, (this.height - ph) / 2);

		Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 11, ACC1, ACC2);
		Gfx.rrect(g, px, py, pw, ph, 10, 0xFF161A38, 0xFF1D1238);
		g.drawTextWithShadow(tr, "Конфиги", px + 14, py + 12, TXT);
		String sub = "нажми на конфиг, чтобы загрузить";
		g.drawTextWithShadow(tr, sub, px + pw - 14 - tr.getWidth(sub), py + 12, DIM);
		Gfx.rrect(g, px + 12, py + 28, pw - 24, 2, 1, ACC1, ACC2);

		int y = py + 38;
		if (list.isEmpty()) {
			g.drawTextWithShadow(tr, "Пока нет конфигов. Сохрани текущие настройки ниже.", px + 14, y + 4, DIM);
			y += 24;
		}
		for (int i = 0; i < rows; i++) {
			String name = list.get(i);
			boolean hov = mx >= px + 10 && mx < px + pw - 40 && my >= y && my < y + 20;
			boolean hovDel = mx >= px + pw - 36 && mx < px + pw - 10 && my >= y && my < y + 20;
			Gfx.rrect(g, px + 10, y, pw - 52, 20, 7, hov ? 0x55A98BFF : 0x33FFFFFF);
			g.drawTextWithShadow(tr, name, px + 18, y + 6, hov ? TXT : DIM);
			Gfx.rrect(g, px + pw - 36, y, 26, 20, 7, hovDel ? 0xFFB03A55 : 0x44FF4D6A);
			g.drawTextWithShadow(tr, "x", px + pw - 26, y + 6, TXT);
			if (click && hov) {
				if (Config.loadProfile(name)) {
					this.client.setScreen(new ConfigScreen(parent));
					return;
				}
				say("Не удалось загрузить");
			}
			if (click && hovDel) {
				Config.deleteProfile(name);
				break;
			}
			y += 24;
		}

		int fy = py + ph - 58;
		field.setX(px + 12);
		field.setY(fy);
		field.setWidth(pw - 24 - 106);
		field.render(g, mx, my, delta);
		boolean hovSave = mx >= px + pw - 112 && mx < px + pw - 12 && my >= fy && my < fy + 20;
		Gfx.rrect(g, px + pw - 112, fy, 100, 20, 8, hovSave ? ACC1 : 0xFF3A4A9A, hovSave ? ACC2 : 0xFF4B2E8A);
		g.drawTextWithShadow(tr, "Сохранить", px + pw - 112 + (100 - tr.getWidth("Сохранить")) / 2, fy + 6, TXT);
		if (click && hovSave) {
			String n = field.getText().trim();
			if (n.isEmpty()) say("Введи название");
			else if (Config.saveProfile(n)) {
				say("Сохранено: " + n);
				field.setText("");
			} else say("Не удалось сохранить");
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
