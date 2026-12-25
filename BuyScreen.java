package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Настройки авто-бая: цена, предметы, команда, слоты (нужен ввод текста). */
public class BuyScreen extends Screen {
	private final Screen parent;
	private final List<String[]> labels = new ArrayList<>();
	private final List<int[]> labelPos = new ArrayList<>();

	public BuyScreen(Screen parent) {
		super(Text.literal("Авто-бай"));
		this.parent = parent;
	}

	private static int parseInt(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (Exception e) {
			return -1;
		}
	}

	private void field(int x, int y, int w, String value, String label, Consumer<String> onChange) {
		TextFieldWidget f = new TextFieldWidget(this.textRenderer, x, y, w, 20, Text.literal(label));
		f.setMaxLength(64);
		f.setText(value == null ? "" : value);
		f.setChangedListener(t -> {
			onChange.accept(t);
			Config.save();
		});
		addDrawableChild(f);
		labels.add(new String[]{label});
		labelPos.add(new int[]{x, y - 11});
	}

	@Override
	protected void init() {
		Config c = Config.get();
		labels.clear();
		labelPos.clear();
		int w = 170;
		int lx = this.width / 2 - w - 6;
		int rx = this.width / 2 + 6;
		int y = this.height / 2 - 70;

		addDrawableChild(ButtonWidget.builder(
				Text.literal("Авто-бай: " + (c.abEnabled ? "§aВКЛ" : "§cВЫКЛ")), b -> {
					c.abEnabled = !c.abEnabled;
					b.setMessage(Text.literal("Авто-бай: " + (c.abEnabled ? "§aВКЛ" : "§cВЫКЛ")));
					Config.save();
				}).dimensions(this.width / 2 - 100, y - 34, 200, 20).build());

		field(lx, y + 14, w, c.abMaxPrice, "Макс. цена (5000, 2k, 1.5m)", t -> c.abMaxPrice = t);
		field(rx, y + 14, w, c.abFilter, "Предметы через запятую (пусто = любые)", t -> c.abFilter = t);
		field(lx, y + 52, w, c.abCommand, "Команда аукциона (без /)", t -> c.abCommand = t);
		field(rx, y + 52, w, String.valueOf(c.abConfirmSlot), "Слот подтверждения (-1 = авто)", t -> c.abConfirmSlot = parseInt(t));
		field(lx, y + 90, w, String.valueOf(c.abRefreshSlot), "Слот обновления (-1 = командой)", t -> c.abRefreshSlot = parseInt(t));

		addDrawableChild(ButtonWidget.builder(
				Text.literal("Цена за 1 штуку: " + (c.abPerUnit ? "§aДА" : "§cНЕТ")), b -> {
					c.abPerUnit = !c.abPerUnit;
					b.setMessage(Text.literal("Цена за 1 штуку: " + (c.abPerUnit ? "§aДА" : "§cНЕТ")));
					Config.save();
				}).dimensions(rx, y + 90, w, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> this.close())
				.dimensions(this.width / 2 - 100, y + 126, 200, 20).build());
	}

	@Override
	public void render(DrawContext g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		for (int i = 0; i < labels.size(); i++) {
			g.drawTextWithShadow(this.textRenderer, labels.get(i)[0], labelPos.get(i)[0], labelPos.get(i)[1], 0xFFAAAAAA);
		}
	}

	@Override
	public void close() {
		Config.save();
		this.client.setScreen(parent);
	}
}
