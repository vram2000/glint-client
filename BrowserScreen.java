package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.net.URI;

/** "Браузер": встроить настоящий браузер в игру нельзя, поэтому ссылка открывается в обычном браузере системы. */
public class BrowserScreen extends Screen {
	private final Screen parent;
	private TextFieldWidget url;
	private String msg = "";

	public BrowserScreen(Screen parent) {
		super(Text.literal("Браузер"));
		this.parent = parent;
	}

	private void open(String raw) {
		String u = raw == null ? "" : raw.trim();
		if (u.isEmpty()) return;
		if (!u.contains("://")) u = "https://" + u;
		try {
			Util.getOperatingSystem().open(URI.create(u));
			msg = "Открыто в браузере системы";
		} catch (Throwable t) {
			msg = "Не удалось открыть ссылку";
		}
	}

	@Override
	protected void init() {
		int y = this.height / 2 - 30;
		url = new TextFieldWidget(this.textRenderer, this.width / 2 - 150, y, 300, 20, Text.literal("Ссылка"));
		url.setMaxLength(300);
		url.setPlaceholder(Text.literal("адрес сайта, например youtube.com"));
		addDrawableChild(url);
		setInitialFocus(url);
		addDrawableChild(ButtonWidget.builder(Text.literal("Открыть"), b -> open(url.getText()))
				.dimensions(this.width / 2 - 150, y + 26, 100, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Google"), b -> open("google.com"))
				.dimensions(this.width / 2 - 46, y + 26, 94, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("YouTube"), b -> open("youtube.com"))
				.dimensions(this.width / 2 + 52, y + 26, 98, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> this.close())
				.dimensions(this.width / 2 - 100, y + 56, 200, 20).build());
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		super.render(g, mx, my, delta);
		g.drawTextWithShadow(this.textRenderer, "Ссылка откроется в браузере системы (встроенный браузер в игре недоступен)",
				this.width / 2 - 150, this.height / 2 - 46, 0xFF9AA0C8);
		if (!msg.isEmpty()) g.drawTextWithShadow(this.textRenderer, msg, this.width / 2 - 150, this.height / 2 + 54, 0xFFAAAAAA);
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}
}
