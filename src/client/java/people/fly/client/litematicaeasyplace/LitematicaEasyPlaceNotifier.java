package people.fly.client.litematicaeasyplace;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.client.chat.PendingChatQueue;
import people.fly.config.DebuggedConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reports why Litematica's {@code easyPlaceMode} option was turned on.
 *
 * <p>Litematica stores the option in {@code fi.dy.masa.litematica.config.Configs.Generic.EASY_PLACE_MODE},
 * a malilib {@code ConfigBoolean}. The mixin on {@code ConfigBoolean} calls
 * {@link #onBeforeChange(Object, String)} / {@link #onAfterChange(Object, String)} around the three
 * mutating methods ({@code setBooleanValue}, {@code setValueFromString}, {@code setValueFromJsonElement});
 * only the instance that is identical to {@code EASY_PLACE_MODE} is considered. When the value changes
 * from {@code false} to {@code true}, the call stack is classified to find the trigger source.</p>
 *
 * <p>All Litematica/malilib types are accessed through reflection so this mod does not need a
 * compile-time or runtime dependency on them; the mixin is only applied when Litematica is loaded.</p>
 */
public final class LitematicaEasyPlaceNotifier {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/litematicaeasyplace");
	private static final PendingChatQueue PENDING_CHAT = new PendingChatQueue("litematicaEasyPlace");

	private static final String EASY_PLACE_MODE_NAME = "easyPlaceMode";
	private static final String CONFIGS_GENERIC_CLASS = "fi.dy.masa.litematica.config.Configs$Generic";
	private static final String HOTKEYS_CLASS = "fi.dy.masa.litematica.config.Hotkeys";

	/** Stack frames of these classes mean the change came from malilib/Litematica hotkey handling. */
	private static final String[] HOTKEY_PREFIXES = {
			"fi.dy.masa.malilib.hotkeys.",
			"fi.dy.masa.malilib.event.InputEventHandler",
			"fi.dy.masa.litematica.event.KeyCallbacks"
	};
	/** Stack frames of these classes mean the change came from loading the JSON config file. */
	private static final String[] CONFIG_LOAD_PREFIXES = {
			"fi.dy.masa.litematica.config.Configs",
			"fi.dy.masa.malilib.config.ConfigUtils",
			"fi.dy.masa.malilib.util.JsonUtils"
	};
	/** Stack frames of these classes mean the change came from a malilib/Litematica config screen. */
	private static final String[] GUI_PREFIXES = {
			"fi.dy.masa.litematica.gui.",
			"fi.dy.masa.malilib.gui.",
			"fi.dy.masa.malilib.config.gui."
	};
	/** Stack frames that are not useful when looking for the "other mod" that triggered the change. */
	private static final String[] IGNORED_CALLER_PREFIXES = {
			"java.", "javax.", "jdk.", "sun.", "com.sun.",
			"net.minecraft.", "net.fabricmc.", "org.spongepowered.", "com.mojang.",
			"fi.dy.masa.malilib.", "fi.dy.masa.litematica.",
			"people.fly.",
			"it.unimi.dsi.", "com.google.", "org.slf4j.", "org.apache.", "org.jetbrains.",
			"kotlin.", "scala.", "groovy."
	};

	private static final ThreadLocal<Boolean> BEFORE_VALUE = new ThreadLocal<>();
	private static volatile Boolean lastObserved;

	private static volatile Field easyPlaceModeField;
	private static volatile boolean lookupWarned;

	private LitematicaEasyPlaceNotifier() {
	}

	// ------------------------------------------------------------------ mixin callbacks

	/** Called at HEAD of the ConfigBoolean mutating methods, before the value changes. */
	public static void onBeforeChange(Object configBoolean, String methodName) {
		try {
			if (!isTarget(configBoolean)) {
				return;
			}
			boolean current = readBoolean(configBoolean);
			if (lastObserved == null) {
				lastObserved = current;
			}
			DebuggedConfig.LitematicaEasyPlaceNotifyConfig config = config();
			if (config != null && config.enabled) {
				BEFORE_VALUE.set(current);
			} else {
				BEFORE_VALUE.remove();
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to inspect Litematica easyPlaceMode before change", t);
		}
	}

	/** Called at RETURN of the ConfigBoolean mutating methods, after the value has changed. */
	public static void onAfterChange(Object configBoolean, String methodName) {
		try {
			if (!isTarget(configBoolean)) {
				return;
			}
			Boolean before = BEFORE_VALUE.get();
			BEFORE_VALUE.remove();

			boolean after = readBoolean(configBoolean);
			boolean was = before != null ? before : (lastObserved != null && lastObserved);
			lastObserved = after;

			if (was || !after) {
				return;
			}

			DebuggedConfig.LitematicaEasyPlaceNotifyConfig config = config();
			if (config == null || !config.enabled) {
				return;
			}

			Trigger trigger = classify(methodName, new Throwable().getStackTrace());
			reportEntered(trigger, config);
		} catch (Throwable t) {
			LOGGER.warn("Failed to report Litematica easy place mode change", t);
		}
	}

	/** Fabric client tick: delivers queued notifications once the player is back in a world. */
	public static void flushPendingChat(MinecraftClient client) {
		PENDING_CHAT.flush(client);
	}

	// ------------------------------------------------------------------ reporting

	private static void reportEntered(Trigger trigger, DebuggedConfig.LitematicaEasyPlaceNotifyConfig config) {
		// Snapshot the keys at the moment the mode changes; the messages may be delivered later from the queue.
		List<String> pressedKeys = capturePressedKeys();
		if (config.logReason) {
			LOGGER.info("[debugging-12111] Litematica easy place mode enabled (easyPlaceMode: false -> true); trigger: {}; pressed keys: {}",
					trigger.english(), pressedKeys.isEmpty() ? "none" : String.join(", ", pressedKeys));
		}
		if (config.chatMessage) {
			MinecraftClient client = MinecraftClient.getInstance();
			MutableText message = Text.translatable("debugging-12111.litematicaEasyPlace.message.entered", trigger.toText());
			PENDING_CHAT.sendOrQueue(client, message);
			MutableText keysMessage = Text.translatable("debugging-12111.litematicaEasyPlace.message.pressedKeys",
					formatPressedKeys(pressedKeys));
			PENDING_CHAT.sendOrQueue(client, keysMessage);
		}
	}

	/** Reads all keyboard keys and mouse buttons currently held down, in GLFW code order. */
	private static List<String> capturePressedKeys() {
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

	private static MutableText formatPressedKeys(List<String> keys) {
		if (keys.isEmpty()) {
			return Text.translatable("debugging-12111.litematicaEasyPlace.pressedKeys.none");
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

	/** Classifies the call stack that performed the false -> true transition. */
	static Trigger classify(String methodName, StackTraceElement[] stack) {
		// 1. Config file loading always goes through ConfigBoolean.setValueFromJsonElement (and normally
		//    ConfigUtils.readConfigBase / Configs.loadFromFile / JsonUtils.parseJsonFileAsPath).
		if ("setValueFromJsonElement".equals(methodName) || hasFrameWithPrefix(stack, CONFIG_LOAD_PREFIXES)) {
			return new Trigger(Kind.CONFIG, null);
		}

		// 2. Hotkey callback (KeyCallbackToggleBooleanConfigWithMessage / KeyCallbackToggleBoolean / key handling).
		if (hasFrameWithPrefix(stack, HOTKEY_PREFIXES)) {
			return new Trigger(Kind.HOTKEY, hotkeyKeyDisplay());
		}

		// 3. Malilib/Litematica config GUI (ConfigButtonBoolean, WidgetConfigOption, GuiConfigs, ...).
		if (hasFrameWithPrefix(stack, GUI_PREFIXES)
				|| hasFrameContaining(stack, "BooleanEntry")
				|| hasFrameContaining(stack, "ConfigTypeWrapper")) {
			return new Trigger(Kind.GUI, null);
		}

		// 4. Some other mod (or unknown code) calling the config setter directly.
		String caller = firstForeignCaller(stack);
		if (caller != null) {
			return new Trigger(Kind.OTHER, caller);
		}
		return new Trigger(Kind.UNKNOWN, null);
	}

	private static String hotkeyKeyDisplay() {
		try {
			Class<?> hotkeys = Class.forName(HOTKEYS_CLASS);
			Field field = hotkeys.getField("EASY_PLACE_TOGGLE");
			Object hotkey = field.get(null);
			if (hotkey == null) {
				return "";
			}
			Object keybind = invokeNoArg(hotkey, "getKeybind");
			if (keybind == null) {
				return "";
			}
			Object display = invokeNoArg(keybind, "getKeysDisplayString");
			return display instanceof String text ? text.trim() : "";
		} catch (Throwable t) {
			return "";
		}
	}

	private static boolean hasFrameWithPrefix(StackTraceElement[] stack, String[] prefixes) {
		for (StackTraceElement element : stack) {
			String className = element.getClassName();
			for (String prefix : prefixes) {
				if (className.startsWith(prefix)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasFrameContaining(StackTraceElement[] stack, String needle) {
		for (StackTraceElement element : stack) {
			if (element.getClassName().contains(needle)) {
				return true;
			}
		}
		return false;
	}

	private static String firstForeignCaller(StackTraceElement[] stack) {
		for (StackTraceElement element : stack) {
			String className = element.getClassName();
			boolean ignored = false;
			for (String prefix : IGNORED_CALLER_PREFIXES) {
				if (className.startsWith(prefix)) {
					ignored = true;
					break;
				}
			}
			if (ignored) {
				continue;
			}
			int lambda = className.indexOf("$$Lambda");
			if (lambda >= 0) {
				className = className.substring(0, lambda);
			}
			return className + "." + element.getMethodName();
		}
		return null;
	}

	// ------------------------------------------------------------------ reflection helpers

	private static DebuggedConfig.LitematicaEasyPlaceNotifyConfig config() {
		DebuggedConfig root = DebuggedConfig.get();
		return root != null ? root.litematicaEasyPlaceNotify : null;
	}

	private static boolean isTarget(Object configBoolean) {
		if (configBoolean == null) {
			return false;
		}
		try {
			Object name = invokeNoArg(configBoolean, "getName");
			if (!EASY_PLACE_MODE_NAME.equals(name)) {
				return false;
			}
			Object target = easyPlaceMode();
			return target != null && target == configBoolean;
		} catch (Throwable t) {
			return false;
		}
	}

	private static boolean readBoolean(Object configBoolean) throws Exception {
		Object value = invokeNoArg(configBoolean, "getBooleanValue");
		return value instanceof Boolean b && b;
	}

	private static Object easyPlaceMode() {
		Field field = easyPlaceModeField;
		if (field == null) {
			synchronized (LitematicaEasyPlaceNotifier.class) {
				field = easyPlaceModeField;
				if (field == null) {
					try {
						Class<?> generic = Class.forName(CONFIGS_GENERIC_CLASS);
						field = generic.getField("EASY_PLACE_MODE");
						field.setAccessible(true);
						easyPlaceModeField = field;
					} catch (Throwable t) {
						if (!lookupWarned) {
							lookupWarned = true;
							LOGGER.warn("Could not resolve Litematica Configs.Generic.EASY_PLACE_MODE; easy place notifications are inactive", t);
						}
						return null;
					}
				}
			}
		}
		try {
			return field.get(null);
		} catch (Throwable t) {
			return null;
		}
	}

	private static Object invokeNoArg(Object target, String methodName) throws Exception {
		Method method = target.getClass().getMethod(methodName);
		method.setAccessible(true);
		return method.invoke(target);
	}

	// ------------------------------------------------------------------ trigger description

	enum Kind {
		HOTKEY, GUI, CONFIG, OTHER, UNKNOWN
	}

	record Trigger(Kind kind, String detail) {
		Text toText() {
			return switch (this.kind) {
				case HOTKEY -> this.detail != null && !this.detail.isEmpty()
						? Text.translatable("debugging-12111.litematicaEasyPlace.source.hotkeyWithKey", this.detail)
						: Text.translatable("debugging-12111.litematicaEasyPlace.source.hotkey");
				case GUI -> Text.translatable("debugging-12111.litematicaEasyPlace.source.gui");
				case CONFIG -> Text.translatable("debugging-12111.litematicaEasyPlace.source.config");
				case OTHER -> Text.translatable("debugging-12111.litematicaEasyPlace.source.other", String.valueOf(this.detail));
				case UNKNOWN -> Text.translatable("debugging-12111.litematicaEasyPlace.source.unknown");
			};
		}

		String english() {
			return switch (this.kind) {
				case HOTKEY -> this.detail != null && !this.detail.isEmpty()
						? "hotkey (easyPlaceToggle, key: " + this.detail + ")"
						: "hotkey (easyPlaceToggle)";
				case GUI -> "config GUI (Litematica/MaLiLib config screen)";
				case CONFIG -> "config file load (litematica.json)";
				case OTHER -> "other mod call (" + this.detail + ")";
				case UNKNOWN -> "unknown source";
			};
		}
	}
}
