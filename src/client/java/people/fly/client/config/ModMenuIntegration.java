package people.fly.client.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screen.Screen;

/**
 * Optional Mod Menu integration (only loaded when Mod Menu is installed).
 *
 * <p>The Cloth Config screen builder is isolated in {@link ClothConfigScreenFactory} so that a
 * missing Cloth Config installation does not break class loading here: if Cloth Config is absent
 * the call fails with a {@link NoClassDefFoundError} (or linkage error), which is caught and a
 * small informational screen is returned instead.
 */
public final class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> createScreenSafely(parent);
	}

	private static Screen createScreenSafely(Screen parent) {
		try {
			Screen screen = ClothConfigScreenFactory.create(parent);
			if (screen != null) {
				return screen;
			}
		} catch (Throwable throwable) {
			// Typically NoClassDefFoundError when Cloth Config is not installed, or a broken build.
		}
		return new MissingClothConfigScreen(parent);
	}
}
