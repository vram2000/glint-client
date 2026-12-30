package crystalaura;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.TitleScreen;

/** Подменяет стандартное главное меню на меню Glint (с новогодними фонами). */
public final class GlintTitle {
	private GlintTitle() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof TitleScreen && Config.get().titleCustom) {
				client.execute(() -> {
					if (client.currentScreen == screen) client.setScreen(new GlintTitleScreen());
				});
			}
		});
	}
}
