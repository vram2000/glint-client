package crystalaura;

import crystalaura.mixin.MinecraftClientAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Смена офлайн-аккаунта прямо в игре. */
public final class AccountManager {
	private AccountManager() {}

	public static boolean valid(String nick) {
		return nick != null && nick.matches("[A-Za-z0-9_]{3,16}");
	}

	public static String current() {
		try {
			return MinecraftClient.getInstance().getSession().getUsername();
		} catch (Throwable t) {
			return "?";
		}
	}

	/** Игра запущена через Glint Launcher (папка игры .../glint/<версия>). */
	public static boolean viaGlint() {
		try {
			java.nio.file.Path parent = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().getParent();
			return parent != null && parent.getFileName() != null && parent.getFileName().toString().equals("glint");
		} catch (Throwable t) {
			return false;
		}
	}

	/** Просит лаунчер перезапустить игру с другим ником и закрывает игру. */
	public static boolean requestRestart(String nick) {
		if (!valid(nick) || !viaGlint()) return false;
		try {
			java.nio.file.Path parent = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().getParent();
			java.nio.file.Files.writeString(parent.resolve("restart.json"), "{\"nick\":\"" + nick + "\"}");
			MinecraftClient.getInstance().scheduleStop();
			return true;
		} catch (Throwable t) {
			t.printStackTrace();
			return false;
		}
	}

	public static boolean switchTo(String nick) {
		if (!valid(nick)) return false;
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
			Session s = new Session(nick, uuid, "0", Optional.empty(), Optional.empty());
			((MinecraftClientAccessor) (Object) mc).glintSetSession(s);
			return true;
		} catch (Throwable t) {
			t.printStackTrace();
			return false;
		}
	}
}
