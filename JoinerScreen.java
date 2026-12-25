package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Настройки Joiner: команда для Grief-способа, название лайта для HW/RW. */
public class JoinerScreen extends Screen {
	private final Screen parent;

	public JoinerScreen(Screen parent) {
		super(Text.literal("Joiner"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config c = Config.get();
		int y = this.height / 2 - 40;

		TextFieldWidget cmd = new TextFieldWidget(this.textRenderer, this.width / 2 - 120, y, 240, 20, Text.literal("Команда"));
		cmd.setMaxLength(80);
		cmd.setText(c.jnCommand == null ? "" : c.jnCommand);
		cmd.setChangedListener(t -> {
			c.jnCommand = t;
			Config.save();
		});
		addDrawableChild(cmd);

		TextFieldWidget light = new TextFieldWidget(this.textRenderer, this.width / 2 - 120, y + 44, 240, 20, Text.literal("Лайт"));
		light.setMaxLength(40);
		light.setText(c.jnLight == null ? "" : c.jnLight);
		light.setPlaceholder(Text.literal("например: 50 (пусто = первый попавшийся)"));
		light.setChangedListener(t -> {
			c.jnLight = t;
			Config.save();
		});
		addDrawableChild(light);

		addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> this.close())
				.dimensions(this.width / 2 - 100, y + 84, 200, 20).build());
	}

	@Override
	public void render(DrawContext g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int y = this.height / 2 - 40;
		g.drawTextWithShadow(this.textRenderer, "Команда входа для способа Grief (без /), например: grief",
				this.width / 2 - 120, y - 12, 0xFFAAAAAA);
		g.drawTextWithShadow(this.textRenderer, "Название лайта/анархии для способа Light (ищет по тексту в меню)",
				this.width / 2 - 120, y + 32, 0xFF9AA0C8);
	}

	@Override
	public void close() {
		Config.save();
		this.client.setScreen(parent);
	}
}
