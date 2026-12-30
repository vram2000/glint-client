package crystalaura;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * ИИ-чат внутри игры. Нужен твой собственный API-ключ Anthropic (хранится в конфиге мода, в открытом виде).
 * Запросы идут напрямую на api.anthropic.com.
 */
public class AiChatScreen extends Screen {
	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;

	private static final List<String[]> HISTORY = new ArrayList<>();   // {роль, текст}, живёт, пока открыта игра
	private static volatile boolean busy = false;

	private final Screen parent;
	private TextFieldWidget input;
	private TextFieldWidget keyField;
	private boolean prevL = true;

	public AiChatScreen(Screen parent) {
		super(Text.literal("ИИ-чат"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config c = Config.get();
		input = new TextFieldWidget(this.textRenderer, this.width / 2 - 200, this.height - 40, 330, 20, Text.literal("Вопрос"));
		input.setMaxLength(400);
		input.setPlaceholder(Text.literal("Спроси что-нибудь..."));
		addSelectableChild(input);
		setInitialFocus(input);

		keyField = new TextFieldWidget(this.textRenderer, this.width / 2 - 200, 40, 400, 20, Text.literal("API-ключ"));
		keyField.setMaxLength(200);
		keyField.setText(c.aiKey == null ? "" : c.aiKey);
		keyField.setPlaceholder(Text.literal("API-ключ (sk-ant-...)"));
		keyField.setChangedListener(t -> {
			c.aiKey = t.trim();
			Config.save();
		});
		addSelectableChild(keyField);
	}

	private void send() {
		Config c = Config.get();
		String q = input.getText().trim();
		if (q.isEmpty() || busy) return;
		if (c.aiKey == null || c.aiKey.isBlank()) {
			HISTORY.add(new String[]{"assistant", "Сначала вставь API-ключ в поле сверху."});
			return;
		}
		input.setText("");
		HISTORY.add(new String[]{"user", q});
		busy = true;
		final List<String[]> snapshot = new ArrayList<>(HISTORY.subList(Math.max(0, HISTORY.size() - 8), HISTORY.size()));
		final String key = c.aiKey, model = c.aiModel;
		new Thread(() -> {
			String answer;
			try {
				JsonObject body = new JsonObject();
				body.addProperty("model", model);
				body.addProperty("max_tokens", 700);
				body.addProperty("system", "Ты помощник внутри игры Minecraft. Отвечай коротко и по-русски.");
				JsonArray msgs = new JsonArray();
				for (String[] m : snapshot) {
					JsonObject o = new JsonObject();
					o.addProperty("role", m[0]);
					o.addProperty("content", m[1]);
					msgs.add(o);
				}
				body.add("messages", msgs);
				HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
						.timeout(Duration.ofSeconds(60))
						.header("x-api-key", key)
						.header("anthropic-version", "2023-06-01")
						.header("content-type", "application/json")
						.POST(HttpRequest.BodyPublishers.ofString(body.toString()))
						.build();
				HttpResponse<String> resp = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
				JsonObject r = JsonParser.parseString(resp.body()).getAsJsonObject();
				if (r.has("content")) {
					answer = r.getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString();
				} else if (r.has("error")) {
					answer = "Ошибка: " + r.getAsJsonObject("error").get("message").getAsString();
				} else {
					answer = "Пустой ответ";
				}
			} catch (Exception e) {
				answer = "Не удалось связаться с сервером: " + e.getMessage();
			}
			synchronized (HISTORY) {
				HISTORY.add(new String[]{"assistant", answer});
			}
			busy = false;
		}, "glint-ai").start();
	}

	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		var tr = this.textRenderer;
		Gfx.rrect(g, 0, 0, this.width, this.height, 0, 0xC00C0E26, 0xC02A1250);
		long h = this.client.getWindow().getHandle();
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean click = l && !prevL;
		prevL = l;

		int pw = Math.min(440, this.width - 20), px = (this.width - pw) / 2;
		g.drawTextWithShadow(tr, "ИИ-чат (твой API-ключ Anthropic)", px, 26, TXT);
		keyField.setX(px);
		keyField.setWidth(pw);
		keyField.render(g, mx, my, delta);

		int top = 70, bottom = this.height - 52;
		Gfx.rrect(g, px, top, pw, bottom - top, 9, 0xCC141838, 0xCC1C1236);
		List<String> lines = new ArrayList<>();
		synchronized (HISTORY) {
			for (String[] m : HISTORY) {
				String who = m[0].equals("user") ? "Ты: " : "ИИ: ";
				for (var ol : tr.wrapLines(Text.literal(who + m[1]), pw - 20)) {
					StringBuilder sb = new StringBuilder();
					ol.accept((idx, style, cp) -> {
						sb.appendCodePoint(cp);
						return true;
					});
					lines.add((m[0].equals("user") ? "U" : "A") + sb);
				}
			}
		}
		if (busy) lines.add("A...думаю");
		int maxLines = Math.max(1, (bottom - top - 12) / 11);
		int start = Math.max(0, lines.size() - maxLines);
		int y = top + 8;
		for (int i = start; i < lines.size(); i++) {
			String ln = lines.get(i);
			g.drawTextWithShadow(tr, ln.substring(1), px + 10, y, ln.charAt(0) == 'U' ? ACC1 : TXT);
			y += 11;
		}

		input.setX(px);
		input.setY(this.height - 40);
		input.setWidth(pw - 110);
		input.render(g, mx, my, delta);
		boolean hovSend = mx >= px + pw - 100 && mx < px + pw && my >= this.height - 40 && my < this.height - 20;
		Gfx.rrect(g, px + pw - 100, this.height - 40, 100, 20, 8, hovSend ? ACC1 : 0xFF3A4A9A, hovSend ? ACC2 : 0xFF4B2E8A);
		g.drawTextWithShadow(tr, "Отправить", px + pw - 100 + (100 - tr.getWidth("Отправить")) / 2, this.height - 34, TXT);
		if (click && hovSend) send();
		g.drawTextWithShadow(tr, "Esc - назад", px, this.height - 14, DIM);
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}
}
