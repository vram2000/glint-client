package crystalaura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Меню мода: колонки с модулями. ЛКМ по модулю - вкл/выкл, ПКМ - окно настроек этого модуля.
 */
public class ConfigScreen extends Screen {

	private static final int BG1 = 0xE6171B3A;
	private static final int BG2 = 0xE61C1236;
	private static final int ACC1 = 0xFF4F8CFF;
	private static final int ACC2 = 0xFF9B5CFF;
	private static final int TXT = 0xFFF2F4FF;
	private static final int DIM = 0xFF9AA0C8;
	private static final int OFFC = 0xFF2B3050;

	private enum Cat {
		COMBAT("Combat"), MOVEMENT("Movement"), RENDER("Render"), PLAYER("Player"), MISC("Misc");
		final String title;
		Cat(String t) { title = t; }
	}

	private static class Setting {
		String name;
		int kind; // 0 переключатель, 1 ползунок, 2 бинд, 3 выбор, 4 кнопка
		BooleanSupplier bget;
		Consumer<Boolean> bset;
		double min, max, step;
		DoubleSupplier dget;
		DoubleConsumer dset;
		int bindIdx;
		String[] opts;
		IntSupplier iget;
		IntConsumer iset;
		Runnable run;
		float anim;
	}

	private static class Mod {
		String name, desc;
		Cat cat;
		BooleanSupplier on;
		Consumer<Boolean> set;
		boolean action;
		Runnable click;
		int bindIdx = -1;
		float hov, onA;
		List<Setting> settings = new ArrayList<>();
	}

	private final Screen parent;
	private final List<Mod> mods = new ArrayList<>();

	private final float[] scroll = new float[8];
	private final int[][] colRects = new int[8][4];

	/** Колёсико мыши над колонкой прокручивает её. Возвращает true, если событие обработано. */
	public boolean scrollAt(double mx, double my, double vy) {
		if (open != null) return false;
		for (int i = 0; i < colRects.length; i++) {
			int[] r = colRects[i];
			if (r[2] > 0 && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
				scroll[i] -= (float) vy * 22f;
				return true;
			}
		}
		return false;
	}

	private String query = "";
	private boolean searchFocus = false;
	private final boolean[] prevKeys = new boolean[350];

	private boolean matches(Mod md) {
		return query.isEmpty() || md.name.toLowerCase().contains(query.trim());
	}

	private void typeSearch(long h) {
		for (int k = 32; k <= 90; k++) {
			boolean valid = k == 32 || (k >= 48 && k <= 57) || (k >= 65 && k <= 90);
			if (!valid) continue;
			boolean d = GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS;
			if (searchFocus && d && !prevKeys[k] && query.length() < 24) query += Character.toLowerCase((char) k);
			prevKeys[k] = d;
		}
		boolean bs = GLFW.glfwGetKey(h, GLFW.GLFW_KEY_BACKSPACE) == GLFW.GLFW_PRESS;
		if (searchFocus && bs && !prevKeys[GLFW.GLFW_KEY_BACKSPACE] && !query.isEmpty()) query = query.substring(0, query.length() - 1);
		prevKeys[GLFW.GLFW_KEY_BACKSPACE] = bs;
	}

	private Mod open = null;
	private float openA = 0f;
	private float screenA = 0f;
	private long last = System.nanoTime();
	private boolean prevL = false, prevR = false;
	private Setting dragging = null;
	private int listenBind = -1;
	private boolean waitRelease = false;

	public ConfigScreen(Screen parent, String openName) {
		this(parent);
		if (openName != null) {
			for (Mod md : mods) {
				if (md.name.equals(openName)) {
					open = md;
					openA = 0f;
					break;
				}
			}
		}
	}

	public ConfigScreen(Screen parent) {
		super(Text.literal("Crystal Aura"));
		this.parent = parent;
		buildMods();
	}

	// ===== Описание модулей =====
	private static Setting bool(String n, BooleanSupplier g, Consumer<Boolean> s) {
		Setting x = new Setting();
		x.name = n; x.kind = 0; x.bget = g; x.bset = s; x.anim = g.getAsBoolean() ? 1f : 0f;
		return x;
	}

	private static Setting slider(String n, double min, double max, double step, DoubleSupplier g, DoubleConsumer s) {
		Setting x = new Setting();
		x.name = n; x.kind = 1; x.min = min; x.max = max; x.step = step; x.dget = g; x.dset = s;
		return x;
	}

	private static Setting bind(int idx) {
		Setting x = new Setting();
		x.name = "Клавиша"; x.kind = 2; x.bindIdx = idx;
		return x;
	}

	private static Setting choice(String n, String[] opts, IntSupplier g, IntConsumer s) {
		Setting x = new Setting();
		x.name = n; x.kind = 3; x.opts = opts; x.iget = g; x.iset = s;
		return x;
	}

	private static Setting button(String n, Runnable r) {
		Setting x = new Setting();
		x.name = n; x.kind = 4; x.run = r;
		return x;
	}

	private Mod mod(String name, String desc, Cat cat, BooleanSupplier on, Consumer<Boolean> set) {
		Mod m = new Mod();
		m.name = name; m.desc = desc; m.cat = cat; m.on = on; m.set = set;
		m.onA = on.getAsBoolean() ? 1f : 0f;
		mods.add(m);
		return m;
	}

	private Mod opener(String name, String desc, Cat cat, Runnable r) {
		Mod m = new Mod();
		m.name = name; m.desc = desc; m.cat = cat; m.click = r;
		mods.add(m);
		return m;
	}

	private Mod action(String name, String desc, Cat cat, int bindIdx) {
		Mod m = new Mod();
		m.name = name; m.desc = desc; m.cat = cat; m.action = true; m.bindIdx = bindIdx;
		m.settings.add(bind(bindIdx));
		mods.add(m);
		return m;
	}

	private void buildMods() {
		Config c = Config.get();

		Mod ca = mod("Crystal Aura", "Сам ставит и взрывает кристаллы", Cat.COMBAT,
				CrystalAuraClient::isAuraEnabled, CrystalAuraClient::setAuraEnabled);
		ca.settings.add(bool("Авто-взрыв", () -> c.autoBreak, v -> c.autoBreak = v));
		ca.settings.add(bool("Авто-установка", () -> c.autoPlace, v -> c.autoPlace = v));
		ca.settings.add(bool("Брать кристаллы из хотбара", () -> c.autoSwitch, v -> c.autoSwitch = v));
		ca.settings.add(choice("Блоки под кристалл", new String[]{"Обсидиан + бедрок", "Только обсидиан", "Только бедрок"},
				() -> c.caBase, v -> c.caBase = v));
		ca.settings.add(slider("Дальность", 3, 6, 0.5, () -> c.breakRange, v -> c.breakRange = v));
		ca.settings.add(slider("Задержка взрыва (тики)", 0, 5, 1, () -> c.breakDelay, v -> c.breakDelay = (int) Math.round(v)));
		ca.settings.add(slider("Задержка установки (тики)", 0, 5, 1, () -> c.placeDelay, v -> c.placeDelay = (int) Math.round(v)));
		ca.settings.add(slider("Защита HP (0 = выкл)", 0, 10, 2, () -> c.safeHealth, v -> c.safeHealth = (float) v));
		ca.settings.add(bool("Выключаться при низком HP", () -> c.offOnLowHp, v -> c.offOnLowHp = v));
		ca.settings.add(slider("HP для выключения", 2, 12, 2, () -> c.offHealth, v -> c.offHealth = (float) v));
		ca.settings.add(bool("Умная установка (обсидиан + кристалл)", () -> c.caSmart, v -> c.caSmart = v));
		ca.settings.add(slider("Мин. урон врагу", 2, 20, 1, () -> c.caSmartMin, v -> c.caSmartMin = v));
		ca.settings.add(slider("Макс. урон себе", 2, 20, 1, () -> c.caSelfMax, v -> c.caSelfMax = v));
		ca.settings.add(bind(0));

		Mod ka = mod("Kill Aura", "Наводится на цель и бьёт критами", Cat.COMBAT,
				() -> c.kaEnabled, v -> c.kaEnabled = v);
		ka.settings.add(slider("Дальность", 2, 6, 0.5, () -> c.kaRange, v -> c.kaRange = v));
		ka.settings.add(choice("Приоритет цели", new String[]{"Ближайший", "Меньше HP"}, () -> c.kaPriority, v -> c.kaPriority = v));
		ka.settings.add(slider("Угол обзора (360 = все)", 60, 360, 30, () -> c.kaFov, v -> c.kaFov = (int) Math.round(v)));
		ka.settings.add(bool("Бить через стены", () -> c.kaWalls, v -> c.kaWalls = v));
		ka.settings.add(button("Друзья (не бить)...", () -> this.client.setScreen(new FriendsScreen(this))));
		ka.settings.add(bool("Игроки", () -> c.kaPlayers, v -> c.kaPlayers = v));
		ka.settings.add(bool("Мобы", () -> c.kaMobs, v -> c.kaMobs = v));
		ka.settings.add(bool("Только криты", () -> c.kaOnlyCrits, v -> c.kaOnlyCrits = v));
		ka.settings.add(slider("Мин. падение для крита", 0.05, 1.0, 0.05, () -> c.kaMinFall, v -> c.kaMinFall = v));
		ka.settings.add(bool("Плавное, как у человека", () -> c.kaLegit, v -> c.kaLegit = v));
		ka.settings.add(slider("Макс. скорость поворота", 5, 180, 5, () -> c.kaSmooth, v -> c.kaSmooth = v));
		ka.settings.add(slider("Резкость наведения", 0.15, 0.6, 0.05, () -> c.kaSpeedK, v -> c.kaSpeedK = v));
		ka.settings.add(bool("Сбрасывать спринт", () -> c.kaStopSprint, v -> c.kaStopSprint = v));
		ka.settings.add(bind(4));

		Mod sh = mod("Shield Target", "Держит щит, в падении опускает и бьёт", Cat.COMBAT,
				() -> c.shEnabled, v -> c.shEnabled = v);
		sh.settings.add(slider("Радиус щита", 4, 12, 2, () -> c.shRange, v -> c.shRange = v));
		sh.settings.add(slider("Дальность удара", 2.5, 6, 0.5, () -> c.shHit, v -> c.shHit = v));
		sh.settings.add(bool("Бить только в падении", () -> c.shCrit, v -> c.shCrit = v));
		sh.settings.add(slider("Опускать щит при HP (0 = нет)", 0, 12, 2, () -> c.shLowHp, v -> c.shLowHp = (float) v));
		sh.settings.add(bool("Наводиться на цель", () -> c.shAim, v -> c.shAim = v));
		sh.settings.add(slider("Пауза до щита (тики)", 0, 5, 1, () -> c.shDelay, v -> c.shDelay = (int) Math.round(v)));
		sh.settings.add(bool("Показывать статус над хотбаром", () -> c.shDebug, v -> c.shDebug = v));
		sh.settings.add(bind(7));

		Mod an = mod("Anchor Aura", "Якорь, светокамень, подрыв", Cat.COMBAT,
				() -> c.anEnabled, v -> c.anEnabled = v);
		an.settings.add(slider("Пауза между шагами", 1, 6, 1, () -> c.anDelay, v -> c.anDelay = (int) Math.round(v)));
		an.settings.add(slider("Не взрывать ближе (блоков)", 0, 5, 1, () -> c.anMinDist, v -> c.anMinDist = v));
		an.settings.add(bind(8));

		Mod mc = mod("Mace Helper", "Прыжок, ветровой заряд, удар булавой", Cat.COMBAT,
				() -> c.mcEnabled, v -> c.mcEnabled = v);
		mc.settings.add(slider("Радиус цели", 8, 24, 4, () -> c.mcRange, v -> c.mcRange = v));
		mc.settings.add(slider("Перл, если дальше (0 = нет)", 0, 20, 2, () -> c.mcFar, v -> c.mcFar = v));
		mc.settings.add(bool("Прыжок + ветровой заряд", () -> c.mcWind, v -> c.mcWind = v));
		mc.settings.add(slider("Мин. высота падения", 1.0, 6.0, 0.2, () -> c.mcMinFall, v -> c.mcMinFall = v));
		mc.settings.add(slider("Дальность удара", 2.5, 4.0, 0.5, () -> c.mcHit, v -> c.mcHit = v));
		mc.settings.add(bind(10));

		Mod hb = mod("Hitboxes", "Расширяет хитбоксы игроков (видно в F3+B)", Cat.COMBAT,
				() -> c.hbEnabled, v -> c.hbEnabled = v);
		hb.settings.add(slider("Расширение по ширине", 0.0, 1.0, 0.05, () -> c.hbSize, v -> c.hbSize = v));
		hb.settings.add(slider("Расширение по высоте", 0.0, 1.0, 0.05, () -> c.hbHeight, v -> c.hbHeight = v));
		hb.settings.add(bind(11));

		Mod sbk = mod("Shield Breaker", "Сбивает щит топором", Cat.COMBAT, () -> c.sbEnabled, v -> c.sbEnabled = v);
		sbk.settings.add(slider("Вернуть предмет через (тики)", 1, 20, 1, () -> c.sbBack, v -> c.sbBack = (int) Math.round(v)));
		sbk.settings.add(bind(21));

		Mod tb = mod("Trigger Bot", "Бьёт, когда прицел на игроке", Cat.COMBAT, () -> c.tbEnabled, v -> c.tbEnabled = v);
		tb.settings.add(bool("Только игроки", () -> c.tbPlayersOnly, v -> c.tbPlayersOnly = v));
		tb.settings.add(bool("Только в падении (крит)", () -> c.tbCrit, v -> c.tbCrit = v));
		tb.settings.add(slider("Случайная задержка (тики)", 0, 6, 1, () -> c.tbRand, v -> c.tbRand = (int) Math.round(v)));
		tb.settings.add(bind(12));

		Mod at = mod("Auto Totem", "Сам берёт тотем в левую руку", Cat.COMBAT,
				() -> c.autoTotem, v -> c.autoTotem = v);
		at.settings.add(bool("Только при лоу HP", () -> c.totemLowHpOnly, v -> c.totemLowHpOnly = v));
		at.settings.add(slider("Порог лоу HP", 2, 14, 2, () -> c.totemLowHp, v -> c.totemLowHp = (float) v));
		at.settings.add(bool("Возвращать прежний предмет", () -> c.totemRestore, v -> c.totemRestore = v));
		at.settings.add(bind(23));
		at.settings.add(slider("Задержка (тики)", 0, 10, 1, () -> c.totemDelay, v -> c.totemDelay = (int) Math.round(v)));

		Mod spd = mod("Speed", "Ускоряет движение, авто-прыжок", Cat.MOVEMENT, () -> c.spEnabled, v -> c.spEnabled = v);
		spd.settings.add(slider("Множитель скорости", 1.0, 2.5, 0.1, () -> c.spFactor, v -> c.spFactor = v));
		spd.settings.add(bool("Ускорять и в воздухе", () -> c.spAir, v -> c.spAir = v));
		spd.settings.add(bool("Авто-прыжок", () -> c.spAutoJump, v -> c.spAutoJump = v));
		spd.settings.add(bind(14));

		Mod aj = mod("Auto Jump", "Прыгает сам, пауза между прыжками - твоя", Cat.MOVEMENT, () -> c.ajEnabled, v -> c.ajEnabled = v);
		aj.settings.add(slider("Пауза между прыжками (тики)", 0, 40, 1, () -> c.ajDelay, v -> c.ajDelay = (int) Math.round(v)));
		aj.settings.add(bool("Только когда иду", () -> c.ajMoving, v -> c.ajMoving = v));
		aj.settings.add(bind(20));

		Mod vel = mod("Velocity", "Гасит отдачу при ударах", Cat.MOVEMENT, () -> c.avEnabled, v -> c.avEnabled = v);
		vel.settings.add(slider("Горизонтальная отдача, % (0 = нет)", 0, 100, 10, () -> c.avKeepH, v -> c.avKeepH = (int) Math.round(v)));
		vel.settings.add(slider("Вертикальная отдача, % (0 = нет)", 0, 100, 10, () -> c.avKeepV, v -> c.avKeepV = (int) Math.round(v)));
		vel.settings.add(bind(15));

		Mod inv = mod("InvMove", "Ходьба с открытым инвентарём (W A S D, пробел, Ctrl)", Cat.MOVEMENT, () -> c.imEnabled, v -> c.imEnabled = v);
		inv.settings.add(bind(16));

		Mod nsl = mod("NoSlow", "Без замедления при еде и зарядке", Cat.MOVEMENT, () -> c.nsEnabled, v -> c.nsEnabled = v);
		nsl.settings.add(bind(17));

		Mod fl = mod("Freelook", "Зажми клавишу - камера отдельно от движения", Cat.MOVEMENT, () -> c.flEnabled, v -> c.flEnabled = v);
		fl.settings.add(bind(18));

		action("Elytra Swap", "Элитра <-> нагрудник", Cat.PLAYER, 1);
		action("Firework", "Фейерверк из инвентаря", Cat.PLAYER, 2);
		Mod al = mod("Auto Leave", "Улетает на элитре при низком HP", Cat.MOVEMENT,
				() -> c.autoLeave, v -> c.autoLeave = v);
		al.settings.add(choice("Способ побега", new String[]{"Элитра", "Перл (дальше от врага)", "Перл + элитра"}, () -> c.alMode, v -> c.alMode = v));
		al.settings.add(slider("HP для побега", 2, 14, 2, () -> c.leaveHealth, v -> c.leaveHealth = (float) v));
		al.settings.add(bool("Использовать фейерверк", () -> c.escapeFirework, v -> c.escapeFirework = v));

		Mod pt = mod("Pearl Target", "Кидает перл туда же, куда враг", Cat.PLAYER,
				() -> c.ptEnabled, v -> c.ptEnabled = v);
		pt.settings.add(slider("Реагировать, если враг ближе (0 = любой)", 0, 16, 2, () -> c.ptNear, v -> c.ptNear = v));
		pt.settings.add(slider("Радиус поиска перлов", 30, 120, 10, () -> c.ptRange, v -> c.ptRange = v));
		pt.settings.add(slider("Задержка броска (тики)", 0, 5, 1, () -> c.ptDelay, v -> c.ptDelay = (int) Math.round(v)));
		pt.settings.add(bool("Учитывать свою скорость", () -> c.ptComp, v -> c.ptComp = v));
		pt.settings.add(bind(6));
		action("Ender Pearl", "Перл из инвентаря", Cat.PLAYER, 3);

		Mod ex = mod("Auto EXP", "Быстро кидает пузырьки опыта вниз", Cat.PLAYER,
				() -> c.exEnabled, v -> c.exEnabled = v);
		ex.settings.add(slider("Чинить, если прочность < %", 50, 100, 10, () -> c.exThreshold, v -> c.exThreshold = (int) Math.round(v)));
		ex.settings.add(slider("Скорость (тики)", 0, 5, 1, () -> c.exDelay, v -> c.exDelay = (int) Math.round(v)));
		ex.settings.add(bind(9));

		Mod ab = mod("Auto Buy", "Покупает лоты на аукционе дешевле цены", Cat.MISC,
				() -> c.abEnabled, v -> c.abEnabled = v);
		ab.settings.add(slider("Обновление (тики)", 2, 40, 2, () -> c.abInterval, v -> c.abInterval = (int) Math.round(v)));
		ab.settings.add(bool("Цена за 1 штуку", () -> c.abPerUnit, v -> c.abPerUnit = v));
		ab.settings.add(button("Цена, предметы, команда...", () -> this.client.setScreen(new BuyScreen(this))));
		ab.settings.add(bind(5));

		Mod ad = mod("Auto Duel", "Рассылает запросы на дуэль", Cat.MISC, () -> c.adEnabled, v -> c.adEnabled = v);
		String[] duelOpts = new String[CrystalAuraClient.DUEL_NAMES.length + 1];
		duelOpts[0] = "Любой";
		System.arraycopy(CrystalAuraClient.DUEL_NAMES, 0, duelOpts, 1, CrystalAuraClient.DUEL_NAMES.length);
		ad.settings.add(choice("Режим дуэли", duelOpts, () -> c.adMode, v -> c.adMode = v));
		ad.settings.add(slider("Пауза между запросами (тики)", 40, 400, 20, () -> c.adInterval, v -> c.adInterval = (int) Math.round(v)));
		ad.settings.add(button("Команда и слоты...", () -> this.client.setScreen(new DuelScreen(this))));
		ad.settings.add(bind(13));

		opener("Macros", "Клавиша - команда или сообщение", Cat.MISC,
				() -> this.client.setScreen(new MacroScreen(this)));
		Mod jn = mod("Joiner", "Сам заходит на режим: гриф или HW/RW лайт компасом", Cat.MISC, () -> c.jnEnabled, v -> c.jnEnabled = v);
		jn.settings.add(choice("Способ", new String[]{"Grief (команда)", "Light: Solo", "Light: Duo", "Light: Trio", "Light: Clan"},
				() -> c.jnMode, v -> c.jnMode = v));
		jn.settings.add(slider("Пауза между попытками (тики)", 20, 400, 10, () -> c.jnInterval, v -> c.jnInterval = (int) Math.round(v)));
		jn.settings.add(slider("Слот в меню режимов (-1 = нет)", -1, 53, 1, () -> c.jnSlot, v -> c.jnSlot = (int) Math.round(v)));
		jn.settings.add(button("Команда и название лайта...", () -> this.client.setScreen(new JoinerScreen(this))));
		jn.settings.add(bind(19));

		Mod adr = mod("Auto Drop", "После попа тотема кидает зелье под себя и возвращает тотем", Cat.COMBAT,
				() -> c.adrEnabled, v -> c.adrEnabled = v);
		adr.settings.add(slider("Задержка перед броском (тики)", 0, 10, 1, () -> c.adrDelay, v -> c.adrDelay = (int) Math.round(v)));
		adr.settings.add(bool("Искать любое зелье в хотбаре", () -> c.adrPotion.isBlank(), v -> c.adrPotion = v ? "" : "potion"));

		Mod swk = mod("Safe Walk", "Не даёт сойти с края блока", Cat.MOVEMENT, () -> c.swEnabled, v -> c.swEnabled = v);
		Mod scf = mod("Scaffold", "Ставит блок под ноги", Cat.MOVEMENT, () -> c.scEnabled, v -> c.scEnabled = v);
		scf.settings.add(slider("Пауза между блоками (тики)", 0, 6, 1, () -> c.scDelay, v -> c.scDelay = (int) Math.round(v)));

		Mod eat = mod("Auto Eat", "Сам ест еду из хотбара", Cat.PLAYER, () -> c.aeEnabled, v -> c.aeEnabled = v);
		eat.settings.add(slider("Есть, когда сытость <=", 2, 19, 1, () -> c.aeFood, v -> c.aeFood = (int) Math.round(v)));
		eat.settings.add(slider("Или когда HP <= (0 = выкл)", 0, 18, 2, () -> c.aeHp, v -> c.aeHp = (int) Math.round(v)));
		eat.settings.add(bool("Можно золотые яблоки", () -> c.aeGapples, v -> c.aeGapples = v));

		Mod resp = mod("Auto Respawn", "Сам возрождается после смерти", Cat.PLAYER, () -> c.arEnabled, v -> c.arEnabled = v);
		resp.settings.add(slider("Задержка (тики)", 0, 100, 5, () -> c.arDelay, v -> c.arDelay = (int) Math.round(v)));

		Mod afk = mod("Anti AFK", "Прыгает и крутит головой, чтобы не кикнуло", Cat.PLAYER, () -> c.afkEnabled, v -> c.afkEnabled = v);
		afk.settings.add(slider("Через сколько секунд бездействия", 10, 120, 5, () -> c.afkSeconds, v -> c.afkSeconds = (int) Math.round(v)));

		Mod chs = mod("Chest Stealer", "Забирает всё из открытого сундука", Cat.PLAYER, () -> c.csEnabled, v -> c.csEnabled = v);
		chs.settings.add(slider("Пауза между предметами (тики)", 1, 10, 1, () -> c.csDelay, v -> c.csDelay = (int) Math.round(v)));
		chs.settings.add(bool("Закрывать, когда пусто", () -> c.csClose, v -> c.csClose = v));

		mod("Full Bright", "Яркость как с ночным зрением", Cat.RENDER, () -> c.fbrEnabled, v -> c.fbrEnabled = v);

		opener("Friends", "Ники, на которых не нападают", Cat.MISC,
				() -> this.client.setScreen(new FriendsScreen(this)));

		// ===== Помощники в бою =====
		Mod asm = mod("Aim Assist", "Немного помогает наводиться на противника", Cat.COMBAT, () -> c.asEnabled, v -> c.asEnabled = v);
		asm.settings.add(slider("Дальность", 3, 8, 0.5, () -> c.asRange, v -> c.asRange = v));
		asm.settings.add(slider("Угол обзора", 10, 120, 5, () -> c.asFov, v -> c.asFov = v));
		asm.settings.add(slider("Сила", 0.05, 0.5, 0.05, () -> c.asStrength, v -> c.asStrength = v));
		asm.settings.add(bool("Только при зажатой ЛКМ", () -> c.asOnlyClick, v -> c.asOnlyClick = v));

		Mod abm = mod("Aim Bot", "Автоматически наводится на противника", Cat.COMBAT, () -> c.aimbEnabled, v -> c.aimbEnabled = v);
		abm.settings.add(slider("Дальность", 3, 10, 0.5, () -> c.aimbRange, v -> c.aimbRange = v));
		abm.settings.add(slider("Угол обзора", 20, 180, 10, () -> c.aimbFov, v -> c.aimbFov = v));
		abm.settings.add(slider("Скорость поворота", 10, 180, 10, () -> c.aimbSpeed, v -> c.aimbSpeed = v));

		Mod hsl = mod("Hit Select", "Не даёт ударить слишком рано (до перезарядки)", Cat.COMBAT, () -> c.hsEnabled, v -> c.hsEnabled = v);
		hsl.settings.add(slider("Мин. перезарядка", 0.5, 1.0, 0.05, () -> c.hsMinCd, v -> c.hsMinCd = v));

		Mod rch = mod("Reach", "Бьёт по игроку на линии взгляда чуть дальше (сервер ограничивает ~3-4 блока)", Cat.COMBAT, () -> c.rcEnabled, v -> c.rcEnabled = v);
		rch.settings.add(slider("Дистанция", 3.0, 6.0, 0.1, () -> c.rcDist, v -> c.rcDist = v));

		Mod clk = mod("Auto Clicker", "Удержание ЛКМ на цели = удары с твоим CPS", Cat.COMBAT, () -> c.clEnabled, v -> c.clEnabled = v);
		clk.settings.add(slider("CPS от", 1, 20, 1, () -> c.clMin, v -> c.clMin = (int) Math.round(v)));
		clk.settings.add(slider("CPS до", 1, 20, 1, () -> c.clMax, v -> c.clMax = (int) Math.round(v)));

		Mod wtp = mod("W-Tap", "Сброс спринта сразу после удара (стандартная W)", Cat.COMBAT, () -> c.wtEnabled, v -> c.wtEnabled = v);
		wtp.settings.add(slider("Пауза (тики)", 1, 4, 1, () -> c.wtDelay, v -> c.wtDelay = (int) Math.round(v)));
		Mod stp = mod("S-Tap", "Короткий шаг назад после удара (стандартные W и S)", Cat.COMBAT, () -> c.stEnabled, v -> c.stEnabled = v);
		stp.settings.add(slider("Пауза (тики)", 1, 4, 1, () -> c.stDelay, v -> c.stDelay = (int) Math.round(v)));

		mod("Auto Sprint", "Автоматически включает бег", Cat.MOVEMENT, () -> c.spnEnabled, v -> c.spnEnabled = v);

		// ===== Визуалы =====
		Mod esp = mod("ESP", "Рамки и здоровье игроков", Cat.RENDER, () -> c.espEnabled, v -> c.espEnabled = v);
		esp.settings.add(bool("Рамка", () -> c.espBox, v -> c.espBox = v));
		esp.settings.add(bool("Полоска здоровья", () -> c.espHealth, v -> c.espHealth = v));
		mod("Player Chams", "Подсвечивает модели игроков (свечение сквозь стены)", Cat.RENDER, () -> c.chamsEnabled, v -> c.chamsEnabled = v);
		mod("Name Tags", "Имя, здоровье и дистанция над игроками", Cat.RENDER, () -> c.tagsEnabled, v -> c.tagsEnabled = v);
		mod("Item ESP", "Подписи предметов на земле", Cat.RENDER, () -> c.itemEspEnabled, v -> c.itemEspEnabled = v);
		mod("Tracers", "Линии от центра экрана к игрокам", Cat.RENDER, () -> c.tracersEnabled, v -> c.tracersEnabled = v);
		Mod chn = mod("China Hat", "Шляпа над персонажем (виден вид от третьего лица)", Cat.RENDER, () -> c.chinaEnabled, v -> c.chinaEnabled = v);
		chn.settings.add(bool("Показывать и на других игроках", () -> c.chinaOthers, v -> c.chinaOthers = v));
		Mod brc = mod("Breadcrumbs", "Показывает след твоего движения", Cat.RENDER, () -> c.crumbsEnabled, v -> c.crumbsEnabled = v);
		brc.settings.add(slider("Длина следа", 20, 300, 10, () -> c.crumbsLen, v -> c.crumbsLen = (int) Math.round(v)));
		mod("Block Overlay", "Подсвечивает блок под прицелом", Cat.RENDER, () -> c.boEnabled, v -> c.boEnabled = v);
		Mod ccr = mod("Custom Crosshair", "Свой прицел", Cat.RENDER, () -> c.ccEnabled, v -> c.ccEnabled = v);
		ccr.settings.add(choice("Вид", new String[]{"Крест", "Точка", "Круг"}, () -> c.ccStyle, v -> c.ccStyle = v));
		ccr.settings.add(slider("Зазор", 0, 10, 1, () -> c.ccGap, v -> c.ccGap = (int) Math.round(v)));
		ccr.settings.add(slider("Размер", 2, 14, 1, () -> c.ccSize, v -> c.ccSize = (int) Math.round(v)));
		mod("Damage Particles", "Частицы при получении урона игроками", Cat.RENDER, () -> c.dpEnabled, v -> c.dpEnabled = v);
		Mod wx = mod("Weather Changer", "Меняет отображаемую погоду", Cat.RENDER, () -> c.wxEnabled, v -> c.wxEnabled = v);
		wx.settings.add(choice("Погода", new String[]{"Ясно", "Дождь", "Гроза"}, () -> c.wxMode, v -> c.wxMode = v));
		mod("1.7 Visuals", "Положение руки как в 1.7 (включает Custom Hand)", Cat.RENDER, () -> c.v17, v -> {
			c.v17 = v;
			if (v) {
				c.chEnabled = true;
				c.chX = 0.08; c.chY = -0.06; c.chZ = 0.0; c.chPitch = -8; c.chYaw = 10; c.chRoll = 0; c.chScale = 0.95;
			}
		});

		// ===== Прочее =====
		mod("Click Sounds", "Звук при нажатиях в меню", Cat.MISC, () -> c.clkSound, v -> c.clkSound = v);
		opener("Hub (Ctrl+Tab)", "Друзья, аккаунты, конфиги, ИИ-чат, ссылки", Cat.MISC,
				() -> this.client.setScreen(new HubScreen(this)));

		Mod tool = mod("Auto Tool", "Добыча: сам берёт лучший инструмент", Cat.PLAYER, () -> c.fbEnabled, v -> c.fbEnabled = v);
		tool.settings.add(bind(22));

		opener("Configs", "Свои конфиги: сохранить и загрузить", Cat.MISC,
				() -> this.client.setScreen(new CfgScreen(this)));
		opener("Accounts", "Сменить аккаунт без перезапуска", Cat.MISC,
				() -> this.client.setScreen(new AccountScreen(this)));

		Mod hand = mod("Custom Hand", "Сдвиг, поворот и масштаб руки с предметом", Cat.RENDER,
				() -> c.chEnabled, v -> c.chEnabled = v);
		hand.settings.add(slider("Сдвиг X", -1, 1, 0.05, () -> c.chX, v -> c.chX = v));
		hand.settings.add(slider("Сдвиг Y", -1, 1, 0.05, () -> c.chY, v -> c.chY = v));
		hand.settings.add(slider("Сдвиг Z", -1, 1, 0.05, () -> c.chZ, v -> c.chZ = v));
		hand.settings.add(slider("Поворот X (pitch)", -180, 180, 5, () -> c.chPitch, v -> c.chPitch = v));
		hand.settings.add(slider("Поворот Y (yaw)", -180, 180, 5, () -> c.chYaw, v -> c.chYaw = v));
		hand.settings.add(slider("Поворот Z (roll)", -180, 180, 5, () -> c.chRoll, v -> c.chRoll = v));
		hand.settings.add(slider("Масштаб", 0.5, 2.5, 0.05, () -> c.chScale, v -> c.chScale = v));
		hand.settings.add(bool("Левая рука зеркально", () -> c.chMirror, v -> c.chMirror = v));
		hand.settings.add(button("Сбросить положение руки", () -> {
			c.chX = 0; c.chY = 0; c.chZ = 0; c.chPitch = 0; c.chYaw = 0; c.chRoll = 0; c.chScale = 1.0;
			Config.save();
		}));

		Mod fcam = mod("Freecam", "Камера летает отдельно от игрока", Cat.RENDER,
				() -> c.fcEnabled, v -> {
					c.fcEnabled = v;
					Freecam.active = v;
				});
		fcam.settings.add(slider("Скорость", 0.3, 3.0, 0.1, () -> c.fcSpeed, v -> c.fcSpeed = v));
		fcam.settings.add(bind(24));

		Mod xr = mod("X-Ray Radar", "Список ближайших руд сквозь стены (не меняет рендер мира)", Cat.RENDER,
				() -> c.xrEnabled, v -> c.xrEnabled = v);
		xr.settings.add(slider("Радиус поиска", 8, 48, 4, () -> c.xrRange, v -> c.xrRange = v));
		xr.settings.add(bool("Алмаз", () -> c.xrDiamond, v -> c.xrDiamond = v));
		xr.settings.add(bool("Изумруд", () -> c.xrEmerald, v -> c.xrEmerald = v));
		xr.settings.add(bool("Золото", () -> c.xrGold, v -> c.xrGold = v));
		xr.settings.add(bool("Железо", () -> c.xrIron, v -> c.xrIron = v));
		xr.settings.add(bool("Древние обломки", () -> c.xrAncient, v -> c.xrAncient = v));
		xr.settings.add(bool("Редстоун", () -> c.xrRedstone, v -> c.xrRedstone = v));
		xr.settings.add(bool("Лазурит", () -> c.xrLapis, v -> c.xrLapis = v));
		xr.settings.add(bind(25));

		Mod perf = mod("Performance", "Упрощает тяжёлые проверки для меньшей просадки FPS", Cat.MISC,
				() -> c.pfEnabled, v -> c.pfEnabled = v);
		perf.settings.add(slider("Реже проверять на N тиков", 1, 5, 1, () -> c.pfSkip, v -> c.pfSkip = (int) Math.round(v)));
		perf.settings.add(bool("Облегчить настройки игры", () -> c.pfApply, v -> c.pfApply = v));
		perf.settings.add(slider("Дальность прорисовки (чанки)", 2, 16, 1, () -> c.pfView, v -> c.pfView = (int) Math.round(v)));
		perf.settings.add(slider("Дальность симуляции (чанки)", 5, 12, 1, () -> c.pfSim, v -> c.pfSim = (int) Math.round(v)));
		perf.settings.add(bool("Без теней сущностей", () -> c.pfNoShadows, v -> c.pfNoShadows = v));
		perf.settings.add(bool("Минимум частиц", () -> c.pfMinParticles, v -> c.pfMinParticles = v));

		Mod sky = mod("Sky", "Тема неба (время суток)", Cat.RENDER, () -> c.skyEnabled, v -> c.skyEnabled = v);
		sky.settings.add(choice("Тема", new String[]{"Закат", "Ночь", "Рассвет", "Полдень", "Своё время"},
				() -> c.skyTheme, v -> c.skyTheme = v));
		sky.settings.add(slider("Своё время (тики)", 0, 24000, 500, () -> c.skyTime, v -> c.skyTime = (long) Math.round(v)));
		sky.settings.add(bool("Убирать дождь и грозу", () -> c.skyNoRain, v -> c.skyNoRain = v));

		Mod bg = mod("Menu Background", "Новогодний фон главного меню", Cat.RENDER, () -> c.titleCustom, v -> c.titleCustom = v);
		bg.settings.add(choice("Фон", TitleScenes.NAMES, () -> c.titleBg % 3, v -> c.titleBg = v));

		Mod hud = mod("HUD", "Интерфейс (в чате тяни мышью, колёсико - размер)", Cat.RENDER,
				() -> c.hudEnabled, v -> c.hudEnabled = v);
		hud.settings.add(bool("Ватермарк", () -> c.hudWatermark, v -> c.hudWatermark = v));
		hud.settings.add(bool("Список модулей", () -> c.hudModules, v -> c.hudModules = v));
		hud.settings.add(bool("Координаты", () -> c.hudCoords, v -> c.hudCoords = v));
		hud.settings.add(bool("Зелья (эффекты и время)", () -> c.hudPotions, v -> c.hudPotions = v));
		hud.settings.add(bool("Кулдауны предметов", () -> c.hudCooldowns, v -> c.hudCooldowns = v));
		hud.settings.add(bool("Инфо об игроке (руки, HP, действия)", () -> c.hudTarget, v -> c.hudTarget = v));
		hud.settings.add(bool("Keystrokes (клавиши)", () -> c.hudKeys, v -> c.hudKeys = v));
		hud.settings.add(bool("CPS Counter", () -> c.hudCps, v -> c.hudCps = v));
		hud.settings.add(bool("Ping Display", () -> c.hudPing, v -> c.hudPing = v));
		hud.settings.add(bool("Speed Display", () -> c.hudSpeed, v -> c.hudSpeed = v));
		hud.settings.add(bool("Inventory HUD", () -> c.hudInv, v -> c.hudInv = v));
		hud.settings.add(bool("Session Info", () -> c.hudSession, v -> c.hudSession = v));
		hud.settings.add(button("Сбросить положение элементов", () -> {
			c.hudLayout.clear();
			Config.save();
		}));

		Mod arm = mod("Armor HUD", "Броня без фона, прочность под ней", Cat.RENDER, () -> c.hudArmor, v -> c.hudArmor = v);
		arm.settings.add(choice("Вид прочности", new String[]{"Процент", "Цифры (текущая)", "Текущая/макс"},
				() -> c.hudArmorMode, v -> c.hudArmorMode = v));

		Mod itm = mod("Items HUD", "Меч, еда, перлы, тотемы, пузырьки", Cat.RENDER, () -> c.hudItems, v -> c.hudItems = v);
		itm.settings.add(bool("Меч", () -> c.hudItemSword, v -> c.hudItemSword = v));
		itm.settings.add(bool("Золотые яблоки", () -> c.hudItemFood, v -> c.hudItemFood = v));
		itm.settings.add(bool("Эндер-перлы", () -> c.hudItemPearl, v -> c.hudItemPearl = v));
		itm.settings.add(bool("Тотемы", () -> c.hudItemTotem, v -> c.hudItemTotem = v));
		itm.settings.add(bool("Пузырьки опыта", () -> c.hudItemExp, v -> c.hudItemExp = v));


		Mod map = mod("Minimap", "Миникарта вокруг игрока", Cat.RENDER, () -> c.hudMinimap, v -> c.hudMinimap = v);
		map.settings.add(slider("Радиус (блоков)", 16, 64, 8, () -> c.mapRadius, v -> c.mapRadius = (int) Math.round(v)));
		map.settings.add(bool("Показывать игроков", () -> c.mapPlayers, v -> c.mapPlayers = v));

		sky.settings.add(bool("Эффекты неба (звёзды, метеориты)", () -> c.skyFx, v -> c.skyFx = v));
		sky.settings.add(choice("Цвет неба", new String[]{"Нет", "Космос", "Розовый закат", "Изумруд", "Золото"},
				() -> c.skyTint, v -> c.skyTint = v));
		sky.settings.add(slider("Сила цвета", 0.05, 0.5, 0.05, () -> c.skyTintA, v -> c.skyTintA = v));
		sky.settings.add(bool("Звёзды", () -> c.skyStars, v -> c.skyStars = v));
		sky.settings.add(bool("Метеориты", () -> c.skyMeteors, v -> c.skyMeteors = v));
		sky.settings.add(slider("Метеоритов в секунду", 1, 10, 1, () -> c.skyMeteorRate, v -> c.skyMeteorRate = v));
	}

	// ===== Бинды =====
	private static int getBind(int i) {
		Config c = Config.get();
		return switch (i) {
			case 0 -> c.bindToggle;
			case 1 -> c.bindElytra;
			case 2 -> c.bindFirework;
			case 3 -> c.bindPearl;
			case 4 -> c.bindKillAura;
			case 5 -> c.bindAutoBuy;
			case 6 -> c.bindPearlTarget;
			case 7 -> c.bindShield;
			case 8 -> c.bindAnchor;
			case 9 -> c.bindExp;
			case 10 -> c.bindMace;
			case 11 -> c.bindHitbox;
			case 12 -> c.bindTrigger;
			case 13 -> c.bindDuel;
			case 14 -> c.bindSpeed;
			case 15 -> c.bindVelocity;
			case 16 -> c.bindInvMove;
			case 17 -> c.bindNoSlow;
			case 18 -> c.bindFreelook;
			case 19 -> c.bindJoiner;
			case 20 -> c.bindAutoJump;
			case 21 -> c.bindShieldBreak;
			case 22 -> c.bindAutoTool;
			case 23 -> c.bindTotemSwap;
			case 24 -> c.bindFreecam;
			default -> c.bindXray;
		};
	}

	private static void setBind(int i, int v) {
		Config c = Config.get();
		switch (i) {
			case 0 -> c.bindToggle = v;
			case 1 -> c.bindElytra = v;
			case 2 -> c.bindFirework = v;
			case 3 -> c.bindPearl = v;
			case 4 -> c.bindKillAura = v;
			case 5 -> c.bindAutoBuy = v;
			case 6 -> c.bindPearlTarget = v;
			case 7 -> c.bindShield = v;
			case 8 -> c.bindAnchor = v;
			case 9 -> c.bindExp = v;
			case 10 -> c.bindMace = v;
			case 11 -> c.bindHitbox = v;
			case 12 -> c.bindTrigger = v;
			case 13 -> c.bindDuel = v;
			case 14 -> c.bindSpeed = v;
			case 15 -> c.bindVelocity = v;
			case 16 -> c.bindInvMove = v;
			case 17 -> c.bindNoSlow = v;
			case 18 -> c.bindFreelook = v;
			case 19 -> c.bindJoiner = v;
			case 20 -> c.bindAutoJump = v;
			case 21 -> c.bindShieldBreak = v;
			case 22 -> c.bindAutoTool = v;
			case 23 -> c.bindTotemSwap = v;
			case 24 -> c.bindFreecam = v;
			default -> c.bindXray = v;
		}
	}

	static String keyName(int code) {
		if (code < 0) return "нет";
		if (code >= 1000) return "Мышь " + (code - 1000 + 1);
		if (code >= GLFW.GLFW_KEY_A && code <= GLFW.GLFW_KEY_Z) return String.valueOf((char) code);
		if (code >= GLFW.GLFW_KEY_0 && code <= GLFW.GLFW_KEY_9) return String.valueOf((char) code);
		if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12) return "F" + (code - GLFW.GLFW_KEY_F1 + 1);
		if (code >= GLFW.GLFW_KEY_KP_0 && code <= GLFW.GLFW_KEY_KP_9) return "Num " + (code - GLFW.GLFW_KEY_KP_0);
		return switch (code) {
			case GLFW.GLFW_KEY_SPACE -> "Пробел";
			case GLFW.GLFW_KEY_LEFT_SHIFT -> "LShift";
			case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RShift";
			case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCtrl";
			case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCtrl";
			case GLFW.GLFW_KEY_LEFT_ALT -> "LAlt";
			case GLFW.GLFW_KEY_RIGHT_ALT -> "RAlt";
			case GLFW.GLFW_KEY_TAB -> "Tab";
			case GLFW.GLFW_KEY_ENTER -> "Enter";
			case GLFW.GLFW_KEY_CAPS_LOCK -> "Caps";
			default -> "Key " + code;
		};
	}

	/** Код нажатой клавиши/кнопки мыши (кроме Esc, ЛКМ и ПКМ) или -1. */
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

	private void startListen(int idx) {
		listenBind = idx;
		waitRelease = true;
	}

	// ===== Вспомогательное =====
	private static boolean in(int mx, int my, int x1, int y1, int x2, int y2) {
		return mx >= x1 && mx < x2 && my >= y1 && my < y2;
	}

	private static int rowH(Setting s) {
		return s.kind == 1 ? 28 : 20;
	}

	private static String fmt(double v, double step) {
		if (step >= 1) return String.valueOf((int) Math.round(v));
		return String.valueOf(Math.round(v * 100) / 100.0);
	}

	private void sw(DrawContext g, int x, int y, float a) {
		Gfx.rrect(g, x, y, 26, 12, 6, Gfx.lerp(OFFC, ACC1, a), Gfx.lerp(OFFC, ACC2, a));
		int kx = x + 2 + Math.round(a * 14);
		Gfx.rrect(g, kx, y + 2, 8, 8, 4, 0xFFFFFFFF);
	}

	private static float approach(float cur, float target, float dt, float speed) {
		float d = target - cur;
		float st = Math.min(1f, dt * speed);
		return cur + d * st;
	}

	// ===== Рисование =====
	@Override
	public void render(DrawContext g, int mx, int my, float delta) {
		super.render(g, mx, my, delta);

		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		screenA = Math.min(1f, screenA + dt * 4f);
		float ease = 1f - (float) Math.pow(1f - screenA, 3);
		int slide = Math.round((1f - ease) * 18f);
		var tr = this.textRenderer;

		Gfx.rrect(g, 0, 0, this.width, this.height, 0, Gfx.alpha(0xB00C0E26, ease), Gfx.alpha(0xB02A1250, ease));

		long h = this.client.getWindow().getHandle();
		typeSearch(h);
		boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		boolean r = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
		boolean lClick = l && !prevL;
		boolean rClick = r && !prevR;
		if (lClick && Config.get().clkSound) {
			this.client.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.master(
					net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK, 1.0f));
		}
		prevL = l;
		prevR = r;

		// назначение клавиши
		if (listenBind >= 0) {
			if (lClick) {
				listenBind = -1;
				lClick = false;
			} else {
				int code = scanPressed(h);
				if (waitRelease) {
					if (code < 0) waitRelease = false;
				} else if (code >= 0) {
					setBind(listenBind, code == GLFW.GLFW_KEY_BACKSPACE ? -1 : code);
					listenBind = -1;
					Config.save();
				}
			}
			rClick = false;
		}

		if (!l && dragging != null) {
			dragging = null;
			Config.save();
		}

		boolean panel = open != null;
		openA = approach(openA, panel ? 1f : 0f, dt, 14f);
		float pe = openA;

		// ---- колонки ----
		Cat[] cats = Cat.values();
		int n = cats.length;
		int gap = 8;
		int colW = Math.min(150, (this.width - 30 - gap * (n - 1)) / n);
		int x0 = (this.width - (n * colW + gap * (n - 1))) / 2;
		int y0 = 30 + slide;
		String desc = null;

		for (int ci = 0; ci < n; ci++) {
			Cat cat = cats[ci];
			int x = x0 + ci * (colW + gap);
			List<Mod> list = new ArrayList<>();
			for (Mod m : mods) {
				if (m.cat == cat && matches(m)) list.add(m);
			}
			int fullRows = list.size() * 22;
			int maxH = Math.max(80, this.height - y0 - 52);
			int hgt = Math.min(28 + fullRows + 6, maxH);
			int viewTop = y0 + 28;
			int viewH = hgt - 28 - 6;
			float maxScroll = Math.max(0, fullRows - viewH);
			scroll[ci] = Math.max(0, Math.min(maxScroll, scroll[ci]));
			colRects[ci][0] = x;
			colRects[ci][1] = y0;
			colRects[ci][2] = colW;
			colRects[ci][3] = hgt;
			Gfx.rrect(g, x, y0, colW, hgt, 8, Gfx.alpha(BG1, ease), Gfx.alpha(BG2, ease));
			Gfx.rrect(g, x + 8, y0 + 22, colW - 16, 2, 1, Gfx.alpha(ACC1, ease), Gfx.alpha(ACC2, ease));
			g.drawTextWithShadow(tr, cat.title, x + 10, y0 + 9, Gfx.alpha(TXT, ease));
			String cnt = String.valueOf(list.size());
			g.drawTextWithShadow(tr, cnt, x + colW - 10 - tr.getWidth(cnt), y0 + 9, Gfx.alpha(DIM, ease));

			int y = y0 + 28 - Math.round(scroll[ci]);
			g.enableScissor(x, viewTop, x + colW, viewTop + viewH);
			for (Mod m : list) {
				boolean hov = !panel && in(mx, my, x + 4, y, x + colW - 4, y + 20) && my >= viewTop && my < viewTop + viewH;
				m.hov = approach(m.hov, hov ? 1f : 0f, dt, 14f);
				boolean isOn = !m.action && m.click == null && m.on.getAsBoolean();
				m.onA = approach(m.onA, isOn ? 1f : 0f, dt, 12f);

				if (hov) {
					desc = m.desc;
					if (lClick) {
						if (m.click != null) m.click.run();
						else if (m.action) startListen(m.bindIdx);
						else m.set.accept(!m.on.getAsBoolean());
					}
					if (rClick && !m.settings.isEmpty()) {
						open = m;
						openA = 0f;
						rClick = false;
					}
				}

				// фон строки
				if (m.onA > 0.01f) {
					Gfx.rrect(g, x + 4, y, colW - 8, 20, 6,
							Gfx.alpha(ACC1, 0.30f * m.onA * ease), Gfx.alpha(ACC2, 0.30f * m.onA * ease));
				}
				if (m.hov > 0.01f) Gfx.rrect(g, x + 4, y, colW - 8, 20, 6, Gfx.alpha(0xFFFFFFFF, 0.10f * m.hov * ease));

				int nameCol = Gfx.lerp(DIM, TXT, Math.max(m.onA, m.hov));
				g.drawTextWithShadow(tr, m.name, x + 10, y + 6, Gfx.alpha(nameCol, ease));
				if (m.click != null) {
					g.drawTextWithShadow(tr, ">", x + colW - 16, y + 6, Gfx.alpha(ACC1, ease));
				} else if (m.action) {
					String bn = listenBind == m.bindIdx ? "..." : "[" + keyName(getBind(m.bindIdx)) + "]";
					g.drawTextWithShadow(tr, bn, x + colW - 10 - tr.getWidth(bn), y + 6, Gfx.alpha(ACC1, ease));
				} else {
					sw(g, x + colW - 34, y + 4, m.onA);
					if (!m.settings.isEmpty()) g.drawTextWithShadow(tr, "..", x + colW - 48, y + 5, Gfx.alpha(DIM, ease));
				}
				y += 22;
			}
			g.disableScissor();
			if (maxScroll > 0) {   // полоса прокрутки
				int barH = Math.max(14, (int) (viewH * (viewH / (float) fullRows)));
				int barY = viewTop + (int) ((viewH - barH) * (scroll[ci] / maxScroll));
				Gfx.rrect(g, x + colW - 4, barY, 2, barH, 1, Gfx.alpha(ACC2, ease));
			}
		}

		if (desc != null && !panel) {
			g.drawTextWithShadow(tr, desc, (this.width - tr.getWidth(desc)) / 2, 12, Gfx.alpha(TXT, ease));
		}
		int sbx = this.width / 2 - 100, sby = this.height - 40;
		if (lClick && !panel) searchFocus = in(mx, my, sbx, sby, sbx + 200, sby + 20);
		Gfx.rrect(g, sbx, sby, 200, 20, 9, Gfx.alpha(BG1, ease), Gfx.alpha(BG2, ease));
		String sTxt;
		int sCol;
		if (query.isEmpty() && !searchFocus) {
			sTxt = "Поиск по модулям";
			sCol = DIM;
		} else {
			sTxt = query + ((searchFocus && (System.currentTimeMillis() / 500) % 2 == 0) ? "_" : "");
			sCol = TXT;
		}
		g.drawTextWithShadow(tr, sTxt, sbx + 10, sby + 6, Gfx.alpha(sCol, ease));
		g.drawTextWithShadow(tr, "ЛКМ - вкл/выкл     ПКМ - настройки", (this.width - tr.getWidth("ЛКМ - вкл/выкл     ПКМ - настройки")) / 2,
				this.height - 13, Gfx.alpha(DIM, ease));

		// ---- окно настроек выбранного модуля ----
		if (open != null) {
			Mod m = open;
			int pw = 280;
			int rowsTotal = 0;
			for (Setting s : m.settings) rowsTotal += rowH(s);
			int ncols = rowsTotal > this.height - 66 ? 2 : 1;   // много настроек - две колонки
			int breakIdx = -1;
			int rows = rowsTotal;
			if (ncols == 2) {
				int acc = 0;
				for (int i = 0; i < m.settings.size(); i++) {
					if (acc >= rowsTotal / 2) {
						breakIdx = i;
						break;
					}
					acc += rowH(m.settings.get(i));
				}
				if (breakIdx < 0) breakIdx = m.settings.size();
				rows = Math.max(acc, rowsTotal - acc);
				pw = 2 * 270 + 20;
			}
			int ph = 40 + rows + 10;
			int px = (this.width - pw) / 2;
			int py = Math.max(8, (this.height - ph) / 2) + Math.round((1f - pe) * 16f);

			Gfx.rrect(g, 0, 0, this.width, this.height, 0, Gfx.alpha(0x88060818, pe), Gfx.alpha(0x88100824, pe));
			Gfx.rrect(g, px - 1, py - 1, pw + 2, ph + 2, 10, Gfx.alpha(ACC1, pe), Gfx.alpha(ACC2, pe));
			Gfx.rrect(g, px, py, pw, ph, 9, Gfx.alpha(0xFF161A38, pe), Gfx.alpha(0xFF1D1238, pe));
			g.drawTextWithShadow(tr, m.name, px + 14, py + 10, Gfx.alpha(TXT, pe));
			String hint = "ПКМ - закрыть";
			g.drawTextWithShadow(tr, hint, px + pw - 14 - tr.getWidth(hint), py + 10, Gfx.alpha(DIM, pe));
			Gfx.rrect(g, px + 12, py + 26, pw - 24, 2, 1, Gfx.alpha(ACC1, pe), Gfx.alpha(ACC2, pe));

			boolean inside = in(mx, my, px, py, px + pw, py + ph);
			if ((lClick || rClick) && !inside) {
				open = null;
				lClick = false;
				rClick = false;
			} else if (rClick && inside) {
				open = null;
				rClick = false;
			}

			int y = py + 36;
			if (open != null) {
				int colNow = 0;
				int si = 0;
				for (Setting s : m.settings) {
					if (si == breakIdx) {
						colNow = 1;
						y = py + 36;
					}
					int rh = rowH(s);
					int sx1 = px + 10 + colNow * 280, sx2 = (ncols == 2) ? sx1 + 260 : px + pw - 10;
					boolean sh = in(mx, my, sx1, y, sx2, y + rh);
					if (sh) Gfx.rrect(g, sx1, y, sx2 - sx1, rh - 2, 5, Gfx.alpha(0xFFFFFFFF, 0.07f * pe));

					if (s.kind == 0) {
						if (sh && lClick) s.bset.accept(!s.bget.getAsBoolean());
						boolean v = s.bget.getAsBoolean();
						s.anim = approach(s.anim, v ? 1f : 0f, dt, 14f);
						g.drawTextWithShadow(tr, s.name, sx1 + 6, y + 6, Gfx.alpha(Gfx.lerp(DIM, TXT, s.anim), pe));
						sw(g, sx2 - 32, y + 3, s.anim);
					} else if (s.kind == 1) {
						int bx1 = sx1 + 6, bx2 = sx2 - 6, by = y + 19;
						if (sh && lClick) dragging = s;
						if (dragging == s && l) {
							double t = Math.max(0, Math.min(1, (mx - bx1) / (double) (bx2 - bx1)));
							double v = s.min + t * (s.max - s.min);
							v = Math.round(v / s.step) * s.step;
							v = Math.max(s.min, Math.min(s.max, v));
							s.dset.accept(v);
						}
						double cur = s.dget.getAsDouble();
						double t = Math.max(0, Math.min(1, (cur - s.min) / (s.max - s.min)));
						String vt = fmt(cur, s.step);
						g.drawTextWithShadow(tr, s.name, sx1 + 6, y + 4, Gfx.alpha(TXT, pe));
						g.drawTextWithShadow(tr, vt, bx2 - tr.getWidth(vt), y + 4, Gfx.alpha(ACC1, pe));
						int kx = bx1 + (int) (t * (bx2 - bx1));
						Gfx.rrect(g, bx1, by, bx2 - bx1, 4, 2, Gfx.alpha(OFFC, pe));
						if (kx > bx1) Gfx.rrect(g, bx1, by, kx - bx1, 4, 2, Gfx.alpha(ACC1, pe), Gfx.alpha(ACC2, pe));
						Gfx.rrect(g, kx - 4, by - 3, 8, 10, 4, Gfx.alpha(0xFFFFFFFF, pe));
					} else if (s.kind == 2) {
						if (sh && lClick) startListen(s.bindIdx);
						g.drawTextWithShadow(tr, s.name, sx1 + 6, y + 6, Gfx.alpha(TXT, pe));
						String bn = listenBind == s.bindIdx ? "нажми клавишу..." : "[" + keyName(getBind(s.bindIdx)) + "]";
						g.drawTextWithShadow(tr, bn, sx2 - 6 - tr.getWidth(bn), y + 6, Gfx.alpha(ACC1, pe));
					} else if (s.kind == 3) {
						int idx = s.iget.getAsInt();
						if (sh && lClick) s.iset.accept((idx + 1) % s.opts.length);
						idx = s.iget.getAsInt();
						g.drawTextWithShadow(tr, s.name, sx1 + 6, y + 6, Gfx.alpha(TXT, pe));
						String o = s.opts[Math.max(0, Math.min(idx, s.opts.length - 1))];
						g.drawTextWithShadow(tr, o, sx2 - 6 - tr.getWidth(o), y + 6, Gfx.alpha(ACC1, pe));
					} else {
						if (sh && lClick) s.run.run();
						Gfx.rrect(g, sx1, y, sx2 - sx1, rh - 2, 6,
								Gfx.alpha(ACC1, (sh ? 0.9f : 0.6f) * pe), Gfx.alpha(ACC2, (sh ? 0.9f : 0.6f) * pe));
						g.drawTextWithShadow(tr, s.name, (px + pw / 2) - tr.getWidth(s.name) / 2, y + 6, Gfx.alpha(0xFFFFFFFF, pe));
					}
					y += rh;
					si++;
				}
			}
		}
	}

	@Override
	public void close() {
		Config.save();
		this.client.setScreen(parent);
	}
}
