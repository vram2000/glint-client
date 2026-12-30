package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Настройки авто-дуэли: команда, интервал, слоты режимов и подтверждения. */
public class DuelScreen extends Screen {
	private final Screen parent;
	private final List<String> labels = new ArrayList<>();
	private final List<int[]> pos = new ArrayList<>();

	public DuelScreen(Screen parent) {
		super(Text.literal("Auto Duel"));
		this.parent = parent;
	}

	private static int parseInt(String s, int def) {
		try {
			return Integer.parseInt(s.trim());
		} catch (Exception e) {
			return def;
		}
	}

	private void field(int x, int y, int w, String value, String label, Consumer<String> onChange) {
		TextFieldWidget f = new TextFieldWidget(this.textRenderer, x, y, w, 20, Text.literal(label));
		f.setMaxLength(80);
		f.setText(value == null ? "" : value);
		f.setChangedListener(t -> {
			onChange.accept(t);
			Config.save();
		});
		addDrawableChild(f);
		labels.add(label);
		pos.add(new int[]{x, y - 11});
	}

	@Override
	protected void init() {
		Config c = Config.get();
		labels.clear();
		pos.clear();
		int w = 170;
		int lx = this.width / 2 - w - 6;
		int rx = this.width / 2 + 6;
		int y = this.height / 2 - 60;

		field(lx, y, w, c.adCommand, "Команда ({name} = ник игрока)", t -> c.adCommand = t);
		field(rx, y, w, String.valueOf(c.adInterval), "Пауза между запросами (тики, мин. 40)", t -> c.adInterval = Math.max(40, parseInt(t, 100)));
		field(lx, y + 40, w, c.adModeSlots, "Слоты режимов через запятую (запасной вариант)", t -> c.adModeSlots = t);
		field(rx, y + 40, w, String.valueOf(c.adConfirmSlot), "Слот подтверждения (-1 = авто)", t -> c.adConfirmSlot = parseInt(t, -1));

		addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> this.close())
				.dimensions(this.width / 2 - 100, y + 84, 200, 20).build());
	}

	@Override
	public void render(DrawContext g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		for (int i = 0; i < labels.size(); i++) {
			g.drawTextWithShadow(this.textRenderer, labels.get(i), pos.get(i)[0], pos.get(i)[1], 0xFFAAAAAA);
		}
		g.drawTextWithShadow(this.textRenderer, "Режим дуэли выбирается в меню модуля Auto Duel", this.width / 2 - 120, this.height / 2 - 92, 0xFF9AA0C8);
	}

	@Override
	public void close() {
		Config.save();
		this.client.setScreen(parent);
	}
}
