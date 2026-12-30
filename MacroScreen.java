package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Макросы: клавиша -> команда или сообщение в чат (несколько через ;). */
public class MacroScreen extends Screen {

	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;
	private static final int MAX = 8;

	private final Screen parent;
	private final List<TextFieldWidget> fields = new ArrayList<>();
	private int listening = -1;
	private boolean waitRelease = false;
	private boolean prevL = true;

	public MacroScreen(Screen parent) {
		super(Text.literal("Макросы"));
		this.parent = parent;
	}

	private static String keyName(int code) {
		return ConfigScreen.keyName(code);
	}

	@Override
	protected void init() {
		fields.clear();
		Config c = Config.get();
		int pw = 420;
		int px = (this.width - pw) / 2;
		int py = Math.max(8, (this.height - (90 + MAX * 24)) / 2);
		for (int i = 0; i < c.macros.size(); i++) {
			final Config.Macro m = c.macros.get(i);
			TextFieldWidget f = new TextFieldWidget(this.textRenderer, px + 104, py + 44 + i * 24, pw - 104 - 40, 20, Text.literal("Команда"));
			f.setMaxLength(200);
			f.setText(m.text == null ? "" : m.text);
			f.setPlaceholder(Text.literal("/команда или сообщение; можно несколько через ;"));
			f.setChangedListener(t -> {
				m.text = t;
				Config.save();
			});
			addSelectableChild(f);
			fields.add(f);
		}
	}

	private int scanPressed(long h) {
		for (int k = 32; k <= 348; k++) {
			if (k == GLFW.GLFW_KEY_ESCAPE) continue;
			if (GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS) return k;
		}
		for (int b = 2; b <= 7; b++) {
			if (GLFW.glfwGetMouseButton(h, b) == GLFW.GLFW_PRESS) return 1000 + b;
		}
		return -1;
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		var tr = this.textRenderer;
		Config c = Config.get();
		Gfx.rrect(g, 0, 0, this.width, this.height, 0, 0xC00C0E26, 0xC02A1250);

		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		int pw = 420;
		int px = (this.width - pw) / 2;
		int ph = 90 + MAX * 24;
		int py = Math.max(8, (this.height - ph) / 2);
		Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 11, ACC1, ACC2);
		Gfx.rrect(g, px, py, pw, ph, 10, 0xFF161A38, 0xFF1D1238);
		g.drawTextWithShadow(tr, "Макросы", px + 14, py + 12, TXT);
		String hint = "Клавиша  ->  команда (/home) или текст; несколько через ;";
		g.drawTextWithShadow(tr, hint, px + pw - 14 - tr.getWidth(hint), py + 12, DIM);
		Gfx.rrect(g, px + 12, py + 28, pw - 24, 2, 1, ACC1, ACC2);

		// назначение клавиши
		if (listening >= 0) {
			if (click) {
				listening = -1;
				click = false;
			} else {
				int code = scanPressed(h);
				if (waitRelease) {
					if (code < 0) waitRelease = false;
				} else if (code >= 0) {
					c.macros.get(listening).key = code == GLFW.GLFW_KEY_BACKSPACE ? -1 : code;
					listening = -1;
					Config.save();
				}
			}
		}

		for (int i = 0; i < c.macros.size(); i++) {
			int y = py + 44 + i * 24;
			boolean hovKey = mx >= px + 12 && mx < px + 98 && my >= y && my < y + 20;
			String kn = listening == i ? "..." : keyName(c.macros.get(i).key);
			Gfx.rrect(g, px + 12, y, 86, 20, 7, hovKey ? 0xFF4F5A9A : 0xFF2E3466);
			g.drawTextWithShadow(tr, kn, px + 12 + (86 - tr.getWidth(kn)) / 2, y + 6, listening == i ? ACC1 : TXT);
			if (click && hovKey) {
				listening = i;
				waitRelease = true;
				click = false;
			}
			if (i < fields.size()) fields.get(i).render(g, mx, my, delta);
			boolean hovDel = mx >= px + pw - 34 && mx < px + pw - 12 && my >= y && my < y + 20;
			Gfx.rrect(g, px + pw - 34, y, 22, 20, 7, hovDel ? 0xFFB03A55 : 0x44FF4D6A);
			g.drawTextWithShadow(tr, "x", px + pw - 26, y + 6, TXT);
			if (click && hovDel) {
				c.macros.remove(i);
				Config.save();
				this.client.setScreen(new MacroScreen(parent));
				return;
			}
		}

		int by = py + ph - 32;
		boolean hovAdd = mx >= px + 12 && mx < px + 152 && my >= by && my < by + 20;
		Gfx.rrect(g, px + 12, by, 140, 20, 8, hovAdd ? ACC1 : 0xFF3A4A9A, hovAdd ? ACC2 : 0xFF4B2E8A);
		g.drawTextWithShadow(tr, "+ Добавить макрос", px + 12 + (140 - tr.getWidth("+ Добавить макрос")) / 2, by + 6, TXT);
		if (click && hovAdd && c.macros.size() < MAX) {
			c.macros.add(new Config.Macro());
			Config.save();
			this.client.setScreen(new MacroScreen(parent));
			return;
		}
		boolean hovBack = mx >= px + pw - 112 && mx < px + pw - 12 && my >= by && my < by + 20;
		Gfx.rrect(g, px + pw - 112, by, 100, 20, 8, hovBack ? 0xFF4F5A9A : 0xFF2E3466);
		g.drawTextWithShadow(tr, "Назад", px + pw - 112 + (100 - tr.getWidth("Назад")) / 2, by + 6, TXT);
		if (click && hovBack) this.close();
	}

	@Override
	public void close() {
		Config.save();
		this.client.setScreen(parent);
	}
}
