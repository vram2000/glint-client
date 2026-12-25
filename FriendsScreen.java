package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Друзья: ники, на которых не нападают кил-аура, щит, триггер и булава. Можно добавить несколько. */
public class FriendsScreen extends Screen {

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private final Screen parent;
	private TextFieldWidget field;
	private boolean prevL = true;
	private String msg = "";
	private long msgUntil = 0;

	public FriendsScreen(Screen parent) {
		super(Text.literal("Друзья"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		field = new TextFieldWidget(this.textRenderer, this.width / 2 - 100, this.height / 2, 150, 20, Text.literal("Ник"));
		field.setMaxLength(16);
		field.setPlaceholder(Text.literal("Ник друга"));
		addSelectableChild(field);
		setInitialFocus(field);
	}

	private void say(String s) {
		msg = s;
		msgUntil = System.currentTimeMillis() + 3000;
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		var tr = this.textRenderer;
		Gfx.rrect(g, 0, 0, this.width, this.height, 0, 0xC00C0E26, 0xC02A1250);

		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		List<String> list = Config.get().friends;
		int rows = Math.min(list.size(), 8);
		int pw = 300;
		int ph = 110 + Math.max(1, rows) * 24 + 20;
		int px = (this.width - pw) / 2;
		int py = Math.max(8, (this.height - ph) / 2);

		Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 11, ACC1, ACC2);
		Gfx.rrect(g, px, py, pw, ph, 10, 0xFF161A38, 0xFF1D1238);
		g.drawTextWithShadow(tr, "Друзья (на них не нападают)", px + 14, py + 12, TXT);
		Gfx.rrect(g, px + 12, py + 28, pw - 24, 2, 1, ACC1, ACC2);

		int y = py + 38;
		if (list.isEmpty()) {
			g.drawTextWithShadow(tr, "Список пуст. Добавь ник ниже.", px + 14, y + 4, DIM);
			y += 24;
		}
		for (int i = 0; i < rows; i++) {
			boolean hovDel = mx >= px + pw - 36 && mx < px + pw - 10 && my >= y && my < y + 20;
			Gfx.rrect(g, px + 10, y, pw - 52, 20, 7, 0x33FFFFFF);
			g.drawTextWithShadow(tr, list.get(i), px + 18, y + 6, TXT);
			Gfx.rrect(g, px + pw - 36, y, 26, 20, 7, hovDel ? 0xFFB03A55 : 0x44FF4D6A);
			g.drawTextWithShadow(tr, "x", px + pw - 26, y + 6, TXT);
			if (click && hovDel) {
				list.remove(i);
				Config.save();
				break;
			}
			y += 24;
		}

		int fy = py + ph - 58;
		field.setX(px + 12);
		field.setY(fy);
		field.setWidth(pw - 24 - 106);
		field.render(g, mx, my, delta);
		boolean hovAdd = mx >= px + pw - 112 && mx < px + pw - 12 && my >= fy && my < fy + 20;
		Gfx.rrect(g, px + pw - 112, fy, 100, 20, 8, hovAdd ? ACC1 : 0xFF3A4A9A, hovAdd ? ACC2 : 0xFF4B2E8A);
		g.drawTextWithShadow(tr, "Добавить", px + pw - 112 + (100 - tr.getWidth("Добавить")) / 2, fy + 6, TXT);
		if (click && hovAdd) {
			String n = field.getText().trim();
			if (!n.matches("[A-Za-z0-9_]{3,16}")) say("Ник: 3-16 символов, буквы, цифры и _");
			else if (list.stream().anyMatch(f -> f.equalsIgnoreCase(n))) say("Такой ник уже есть");
			else {
				list.add(n);
				Config.save();
				field.setText("");
				say("Добавлен: " + n);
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
		Config.save();
		this.client.setScreen(parent);
	}
}
