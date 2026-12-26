package people.fly.client.input;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads all keyboard keys and mouse buttons that are currently held down and formats them for
 * diagnostic chat messages.
 *
 * <p>The raw GLFW state is used (instead of the vanilla {@code KeyBinding} state) on purpose:
 * when a screen is opened, vanilla clears every key binding via {@code KeyBinding.unpressAll()},
 * but the physical keys are still held. Showing the raw state makes that difference visible in
 * the diagnostics.</p>
 */
public final class PressedKeys {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/input");

	private PressedKeys() {
	}

	/** {@return the localized names of all currently held keys and mouse buttons, in GLFW code order} */
	public static List<String> capture() {
		try {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client == null || !client.isOnThread() || client.getWindow() == null) {
				return List.of();
			}
			long handle = client.getWindow().getHandle();
			if (handle == 0L) {
				return List.of();
			}
			List<String> keys = new ArrayList<>();
			for (int key = GLFW.GLFW_KEY_SPACE; key <= GLFW.GLFW_KEY_LAST; key++) {
				if (GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS) {
					keys.add(InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString());
				}
			}
			for (int button = GLFW.GLFW_MOUSE_BUTTON_1; button <= GLFW.GLFW_MOUSE_BUTTON_LAST; button++) {
				if (GLFW.glfwGetMouseButton(handle, button) == GLFW.GLFW_PRESS) {
					keys.add(InputUtil.Type.MOUSE.createFromCode(button).getLocalizedText().getString());
				}
			}
			return keys;
		} catch (Throwable t) {
			LOGGER.debug("Failed to read currently pressed keys", t);
			return List.of();
		}
	}

	/** {@return a comma separated text of {@code keys}, or the localized {@code noneTranslationKey} when empty} */
	public static MutableText format(List<String> keys, String noneTranslationKey) {
		if (keys.isEmpty()) {
			return Text.translatable(noneTranslationKey);
		}
		MutableText result = Text.literal("");
		for (int i = 0; i < keys.size(); i++) {
			if (i > 0) {
				result.append(Text.literal(", "));
			}
			result.append(Text.literal(keys.get(i)));
		}
		return result;
	}
}
