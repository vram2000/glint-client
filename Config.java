package crystalaura;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
	// Кристалл-аура
	public boolean autoBreak = true;
	public boolean autoPlace = true;
	public boolean autoSwitch = true;
	public double breakRange = 4.5;
	public int breakDelay = 1;
	public int placeDelay = 1;
	public float safeHealth = 0f;       // 0 = выкл
	public boolean offOnLowHp = false;  // выключать ауру при низком HP
	public float offHealth = 6f;

	// HUD (расширенный)
	public boolean hudItems = true;
	public boolean hudPotions = true;
	public boolean hudCooldowns = true;
	public boolean hudMinimap = true;
	public int hudArmorMode = 0;          // 0 процент, 1 цифры (текущая), 2 текущая/макс
	public boolean hudItemSword = true;
	public boolean hudItemFood = true;
	public boolean hudItemPearl = true;
	public boolean hudItemTotem = true;
	public boolean hudItemExp = true;
	public int mapRadius = 32;
	public boolean mapPlayers = true;
	public java.util.Map<String, double[]> hudLayout = new java.util.HashMap<>();

	// Trigger Bot
	public boolean tbEnabled = false;
	public boolean tbPlayersOnly = true;
	public boolean tbCrit = false;
	public int tbRand = 2;               // случайная задержка 0..N тиков

	// Auto Duel
	public boolean adEnabled = false;
	public String adCommand = "duel {name}";
	public int adInterval = 100;         // тиков между запросами
	public String adModeSlots = "";      // слоты режимов через запятую (пусто = случайный непустой)
	public int adConfirmSlot = -1;       // слот "готов" (-1 = искать автоматически)
	public int adMode = 0;               // 0 любой, 1..9 - режим по названию

	// Joiner: заходит на режим (например гриф), пока он не пустит
	public boolean jnEnabled = false;
	public String jnCommand = "grief";   // команда входа (без /)
	public int jnInterval = 60;          // тиков между попытками (мин. 20)
	public int jnSlot = -1;              // слот в меню выбора режима (-1 = не нажимать)
	public int jnMode = 0;                // 0 Grief (команда), 1 Solo, 2 Duo, 3 Trio, 4 Clan (компас)
	public String jnLight = "";           // название лайта (анархии), пусто = первый подходящий

	// Auto Jump: прыгает через заданную паузу
	public boolean ajEnabled = false;
	public int ajDelay = 10;             // тиков между прыжками
	public boolean ajMoving = false;     // только когда идёшь

	// Shield Breaker: сбивает щит топором
	public boolean sbEnabled = false;
	public int sbBack = 4;               // через сколько тиков вернуть прежний предмет

	// Auto Tool: быстрая добыча - сам берёт лучший инструмент
	public boolean fbEnabled = false;

	// Velocity (антиотдача)
	public boolean avEnabled = false;
	public int avKeepH = 0;              // сколько горизонтальной отдачи оставить, %
	public int avKeepV = 0;              // сколько вертикальной отдачи оставить, %

	// Движение
	public boolean imEnabled = false;    // ходить с открытым инвентарём
	public boolean nsEnabled = false;    // без замедления при еде/зарядке
	public boolean flEnabled = true;     // свободный обзор на Alt

	// Авто-побег: 0 элитра, 1 перл, 2 перл + элитра
	public int alMode = 0;

	// Умная установка кристаллов
	public boolean caSmart = false;
	public double caSmartMin = 6;        // мин. урон врагу
	public double caSelfMax = 6;         // макс. урон себе

	// Mace Helper (уточнения)
	public double mcMinFall = 1.6;
	public double mcHit = 3.0;

	// Target HUD
	public boolean hudTarget = true;

	// Speed
	public boolean spEnabled = false;
	public double spFactor = 1.1;        // множитель к скорости ходьбы/бега
	public boolean spAir = true;         // ускорять и в воздухе
	public boolean spAutoJump = false;   // авто-прыжок при движении

	// Эффекты неба (звёзды, метеориты, цвет) поверх обзора
	public boolean skyFx = false;
	public int skyTint = 1;              // 0 нет, 1 космос, 2 розовый, 3 изумруд, 4 золото
	public double skyTintA = 0.22;
	public boolean skyStars = true;
	public boolean skyMeteors = true;
	public double skyMeteorRate = 3;     // метеоритов в секунду

	// Макросы
	public static class Macro {
		public int key = -1;
		public String text = "";
	}
	public java.util.List<Macro> macros = new java.util.ArrayList<>();

	// Totem (доработка)
	public boolean totemLowHpOnly = false;
	public float totemLowHp = 8f;
	public boolean totemRestore = true;

	// Auto Drop (контр-тотем после попа)
	public boolean adrEnabled = false;
	public int adrDelay = 0;         // тиков паузы перед броском зелья
	public String adrPotion = "";    // название предмета (пусто = любое зелье из хотбара)

	// Custom Hand
	public boolean chEnabled = false;
	public double chX = 0, chY = 0, chZ = 0;
	public double chPitch = 0, chYaw = 0, chRoll = 0;
	public double chScale = 1.0;

	// Freecam
	public boolean fcEnabled = false;
	public double fcSpeed = 1.0;

	// X-Ray (бета)
	public boolean xrEnabled = false;
	public double xrRange = 32;
	public boolean xrDiamond = true, xrEmerald = true, xrGold = true, xrIron = false, xrAncient = true, xrRedstone = false, xrLapis = false;

	// Performance
	public boolean pfEnabled = true;
	public int pfSkip = 2;   // раз в сколько тиков считать тяжёлые сканы

	// Друзья: на них не нападают кил-аура, щит, триггер и булава
	public java.util.List<String> friends = new java.util.ArrayList<>();

	// Auto Eat
	public boolean aeEnabled = false;
	public int aeFood = 14;              // есть, когда сытость <= этого (из 20)
	public int aeHp = 0;                 // или когда HP <= этого (0 = выкл)
	public boolean aeGapples = false;    // можно ли есть золотые яблоки

	// Auto Respawn / Anti AFK / Full Bright / Safe Walk / Scaffold / Chest Stealer
	public boolean arEnabled = false;
	public int arDelay = 10;
	public boolean afkEnabled = false;
	public int afkSeconds = 45;
	public boolean fbrEnabled = false;
	public boolean swEnabled = false;
	public boolean scEnabled = false;
	public int scDelay = 1;
	public boolean csEnabled = false;
	public int csDelay = 2;
	public boolean csClose = false;

	// Помощники в бою
	public boolean asEnabled = false;
	public double asRange = 5, asFov = 40, asStrength = 0.18;
	public boolean asOnlyClick = true;
	public boolean aimbEnabled = false;
	public double aimbRange = 6, aimbFov = 90, aimbSpeed = 60;
	public boolean hsEnabled = false;
	public double hsMinCd = 0.9;
	public boolean spnEnabled = false;
	public boolean wtEnabled = false;
	public int wtDelay = 1;
	public boolean stEnabled = false;
	public int stDelay = 1;
	public boolean rcEnabled = false;
	public double rcDist = 3.8;
	public boolean clEnabled = false;
	public int clMin = 8, clMax = 12;

	// ESP-набор (рисуется поверх экрана через проекцию, без смены рендера)
	public boolean espEnabled = false;
	public boolean espBox = true, espHealth = true;
	public boolean tracersEnabled = false;
	public boolean tagsEnabled = false;
	public boolean itemEspEnabled = false;
	public boolean chamsEnabled = false;
	public boolean chinaEnabled = false;
	public boolean chinaOthers = false;
	public boolean crumbsEnabled = false;
	public int crumbsLen = 80;
	public boolean boEnabled = false;
	public boolean dpEnabled = false;
	public boolean ccEnabled = false;
	public int ccStyle = 0;
	public int ccGap = 3, ccSize = 5;
	public boolean wxEnabled = false;
	public int wxMode = 0;               // 0 ясно, 1 дождь, 2 гроза
	public boolean clkSound = true;

	// HUD-виджеты
	public boolean hudKeys = false, hudCps = false, hudPing = false, hudSpeed = false, hudInv = false, hudSession = false;

	// Custom Hand (дополнительно)
	public boolean chMirror = true;      // левая рука зеркально
	public boolean v17 = false;          // пресет "1.7 Visuals"

	// Производительность (применяются к настройкам игры)
	public boolean pfApply = false;
	public int pfView = 8, pfSim = 6;
	public boolean pfNoShadows = true, pfNoClouds = true, pfMinParticles = true;

	// Hub / ИИ-чат
	public String aiKey = "";
	public String aiModel = "claude-haiku-5-5";

	// Общие настройки
	public int kaPriority = 0;        // 0 ближайший, 1 с наименьшим HP
	public int kaFov = 360;           // угол обзора для целей
	public boolean kaWalls = false;   // бить через стены
	public double kaSpeedK = 0.35;    // резкость наведения (больше = быстрее)
	public boolean shDebug = false;   // показывать статус щита над хотбаром
	public boolean skyEnabled = false;
	public int skyTheme = 0;          // 0 закат, 1 ночь, 2 рассвет, 3 полдень, 4 своё время
	public long skyTime = 13000;
	public boolean skyNoRain = true;
	public boolean titleCustom = false;   // по умолчанию выключено (стабильнее)
	public int titleBg = 0;
	public java.util.List<String> accounts = new java.util.ArrayList<>();
	public boolean kaLegit = true;    // плавное "человеческое" наведение и случайные задержки
	public int caBase = 0;            // блоки под кристалл: 0 обсидиан+бедрок, 1 обсидиан, 2 бедрок
	public double ptNear = 8;         // перл-таргет: реагировать, если враг ближе N блоков (0 = любой)
	public boolean ptComp = true;     // учитывать свою скорость при расчёте броска
	public boolean hudEnabled = true;
	public boolean hudWatermark = true;
	public boolean hudModules = true;
	public boolean hudArmor = true;
	public boolean hudCoords = true;

	// Автопобег на элитре
	public boolean autoLeave = false;
	public float leaveHealth = 6f;
	public boolean escapeFirework = true;

	// Авто-тотем
	public boolean autoTotem = false;
	public int totemDelay = 0;

	// Килл-аура
	public boolean kaEnabled = false;
	public double kaRange = 3.0;
	public boolean kaPlayers = true;
	public boolean kaMobs = false;
	public boolean kaOnlyCrits = true;   // бить только в падении (крит)
	public double kaMinFall = 0.1;       // мин. высота падения для крита
	public double kaSmooth = 45;         // градусов за тик, 0 = мгновенно
	public boolean kaStopSprint = true;  // сбрасывать спринт перед ударом (нужно для крита)

	// Перл-таргет
	public boolean ptEnabled = false;
	public double ptRange = 60;      // радиус, в котором ловим перлы врагов
	public int ptDelay = 0;          // тиков до броска

	// Щит-таргет
	public boolean shEnabled = false;
	public double shRange = 6;       // при каком расстоянии до врага держим щит
	public double shHit = 3.0;       // дальность удара
	public boolean shAim = true;     // наводиться на цель
	public int shDelay = 1;          // пауза до поднятия щита после удара
	public boolean shCrit = true;    // бить только в падении после прыжка (крит)
	public float shLowHp = 8f;       // при таком HP и ниже щит отпускается (0 = не отпускать)

	// Auto EXP
	public boolean exEnabled = false;
	public int exThreshold = 90;      // чинить, если прочность брони ниже N%
	public int exDelay = 1;           // тиков между пузырьками

	// Mace helper
	public boolean mcEnabled = false;
	public double mcRange = 16;       // радиус поиска цели
	public double mcFar = 10;         // дальше этого - кидаем перл (0 = не кидать)
	public boolean mcWind = true;     // прыжок + ветровой заряд под себя

	// Хитбоксы (расширенное попадание по игрокам)
	public boolean hbEnabled = false;
	public double hbSize = 0.3;       // на сколько расширить хитбокс
	public double hbReach = 4.0;      // (не используется)
	public double hbHeight = 0.2;     // расширение по высоте

	// Якорь-аура
	public boolean anEnabled = false;
	public int anDelay = 2;           // тиков между шагами
	public double anMinDist = 3.0;    // не взрывать ближе (защита от урона себе)

	// Авто-бай
	public boolean abEnabled = false;
	public String abCommand = "ah";
	public String abMaxPrice = "0";
	public String abFilter = "";
	public int abConfirmSlot = -1;   // -1 = искать автоматически
	public int abRefreshSlot = -1;   // -1 = обновлять повторным открытием командой
	public boolean abPerUnit = false; // сравнивать цену за 1 штуку, а не за весь лот
	public int abInterval = 10;      // тиков между обновлениями

	// Бинды: код клавиши GLFW, 1000+N = кнопка мыши N, -1 = не назначено
	public int bindToggle = GLFW.GLFW_KEY_R;
	public int bindElytra = GLFW.GLFW_KEY_G;
	public int bindFirework = GLFW.GLFW_KEY_H;
	public int bindPearl = GLFW.GLFW_KEY_V;
	public int bindKillAura = GLFW.GLFW_KEY_K;
	public int bindAutoBuy = GLFW.GLFW_KEY_J;
	public int bindPearlTarget = GLFW.GLFW_KEY_B;
	public int bindShield = GLFW.GLFW_KEY_N;
	public int bindAnchor = GLFW.GLFW_KEY_M;
	public int bindExp = GLFW.GLFW_KEY_X;
	public int bindMace = GLFW.GLFW_KEY_C;
	public int bindHitbox = GLFW.GLFW_KEY_Z;
	public int bindTrigger = -1;
	public int bindDuel = -1;
	public int bindSpeed = -1;
	public int bindVelocity = -1;
	public int bindInvMove = -1;
	public int bindNoSlow = -1;
	public int bindFreelook = GLFW.GLFW_KEY_LEFT_ALT;
	public int bindJoiner = -1;
	public int bindAutoJump = -1;
	public int bindShieldBreak = -1;
	public int bindAutoTool = -1;
	public int bindTotemSwap = -1;
	public int bindFreecam = -1;
	public int bindXray = -1;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	public static Config get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("crystalaura.json");
	}

	public static void load() {
		try {
			Path p = path();
			if (Files.exists(p)) {
				Config c = GSON.fromJson(Files.readString(p), Config.class);
				if (c != null) instance = c;
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	// ===== Профили (кфг) =====
	public static java.nio.file.Path profilesDir() {
		return FabricLoader.getInstance().getConfigDir().resolve("crystalaura-profiles");
	}

	private static String safeName(String n) {
		return n == null ? "" : n.trim().replaceAll("[^A-Za-z0-9_\\-А-Яа-я ]", "").trim();
	}

	public static java.util.List<String> listProfiles() {
		java.util.List<String> out = new java.util.ArrayList<>();
		try {
			if (!Files.isDirectory(profilesDir())) return out;
			try (var st = Files.list(profilesDir())) {
				st.forEach(p -> {
					String f = p.getFileName().toString();
					if (f.endsWith(".json")) out.add(f.substring(0, f.length() - 5));
				});
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		java.util.Collections.sort(out);
		return out;
	}

	public static boolean saveProfile(String name) {
		String n = safeName(name);
		if (n.isEmpty()) return false;
		try {
			Files.createDirectories(profilesDir());
			Files.writeString(profilesDir().resolve(n + ".json"), GSON.toJson(instance));
			return true;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	public static boolean loadProfile(String name) {
		try {
			Path p = profilesDir().resolve(safeName(name) + ".json");
			if (!Files.exists(p)) return false;
			Config loaded = GSON.fromJson(Files.readString(p), Config.class);
			if (loaded == null) return false;
			loaded.accounts = instance.accounts;   // аккаунты не затираем
			instance = loaded;
			save();
			return true;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	public static void deleteProfile(String name) {
		try {
			Files.deleteIfExists(profilesDir().resolve(safeName(name) + ".json"));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static void save() {
		try {
			Files.writeString(path(), GSON.toJson(instance));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
}
