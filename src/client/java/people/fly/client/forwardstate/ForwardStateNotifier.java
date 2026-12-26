package people.fly.client.forwardstate;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.client.chat.PendingChatQueue;
import people.fly.client.input.PressedKeys;
import people.fly.config.DebuggedConfig;

import java.util.List;

/**
 * Reports interruptions of the vanilla forward movement state.
 *
 * <p>The state that is observed is the pressed state of the vanilla forward key binding
 * ({@code MinecraftClient.options.forwardKey}). The mixin on {@code KeyBinding.setPressed}
 * calls {@link #onKeyBindingSetPressed(KeyBinding, boolean)} at HEAD, so the old value is still
 * visible there. Whenever the forward binding changes from pressed to not pressed, the call stack
 * is classified to find out what ended the state:</p>
 *
 * <ul>
 *   <li>{@code MinecraftClient.setScreen} / {@code KeyBinding.unpressAll}: a screen was opened and
 *       vanilla cleared every key binding (the physical forward key may still be held);</li>
 *   <li>{@code Keyboard.onKey} / {@code Mouse.onMouseButton} / {@code KeyBinding.updatePressedStates}:
 *       the forward key was released;</li>
 *   <li>anything else: another mod changed the forward key binding directly.</li>
 * </ul>
 *
 * <p>Being blocked by blocks or entities never changes the forward key binding, so it is not
 * reported. The keys held at the moment of the interruption are snapshotted with the raw GLFW state
 * (like the Litematica easy-place notification), which shows whether the physical forward key is
 * still held when a screen cleared the binding.</p>
 */
public final class ForwardStateNotifier {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/forwardstate");
	private static final PendingChatQueue PENDING_CHAT = new PendingChatQueue("forwardState");

	/** Stack frames that are not useful when looking for the "other mod" that changed the binding. */
	private static final String[] IGNORED_CALLER_PREFIXES = {
			"java.", "javax.", "jdk.", "sun.", "com.sun.",
			"net.minecraft.", "net.fabricmc.", "org.spongepowered.", "com.mojang.",
			"people.fly.",
			"it.unimi.dsi.", "com.google.", "org.slf4j.", "org.apache.", "org.jetbrains.",
			"kotlin.", "scala.", "groovy."
	};

	private ForwardStateNotifier() {
	}

	// ------------------------------------------------------------------ mixin callback

	/** Called at HEAD of {@code KeyBinding.setPressed(boolean)}, before the field is updated. */
	public static void onKeyBindingSetPressed(KeyBinding binding, boolean pressed) {
		try {
			if (pressed || binding == null || !binding.isPressed()) {
				return;
			}
			MinecraftClient client = MinecraftClient.getInstance();
			if (client == null || client.options == null || binding != client.options.forwardKey) {
				return;
			}
			DebuggedConfig.ForwardStateNotifyConfig config = config();
			if (config == null || !config.enabled) {
				return;
			}
			report(client, config);
		} catch (Throwable t) {
			LOGGER.warn("Failed to report forward state interruption", t);
		}
	}

	/** Fabric client tick: delivers queued notifications once the player is back in a world. */
	public static void flushPendingChat(MinecraftClient client) {
		PENDING_CHAT.flush(client);
	}

	// ------------------------------------------------------------------ reporting

	private static void report(MinecraftClient client, DebuggedConfig.ForwardStateNotifyConfig config) {
		// Snapshot the keys at the moment the state ends; the messages may be delivered later from the queue.
		List<String> pressedKeys = PressedKeys.capture();
		Trigger trigger = classify(client, new Throwable().getStackTrace());
		String forwardKeyName = forwardKeyName(client);
		if (config.logReason) {
			LOGGER.info("[debugging-12111] Forward state interrupted (forwardKey: true -> false); forward key: {}; trigger: {}; pressed keys: {}",
					forwardKeyName, trigger.english(), pressedKeys.isEmpty() ? "none" : String.join(", ", pressedKeys));
		}
		if (config.chatMessage) {
			MutableText message = Text.translatable("debugging-12111.forwardState.message.interrupted",
					forwardKeyName, trigger.toText());
			PENDING_CHAT.sendOrQueue(client, message);
			MutableText keysMessage = Text.translatable("debugging-12111.forwardState.message.pressedKeys",
					PressedKeys.format(pressedKeys, "debugging-12111.forwardState.pressedKeys.none"));
			PENDING_CHAT.sendOrQueue(client, keysMessage);
		}
	}

	private static String forwardKeyName(MinecraftClient client) {
		try {
			if (client.options != null && client.options.forwardKey != null) {
				return client.options.forwardKey.getBoundKeyLocalizedText().getString();
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to read forward key name", t);
		}
		return "?";
	}

	/** Classifies the call stack that changed the forward key binding from pressed to not pressed. */
	static Trigger classify(MinecraftClient client, StackTraceElement[] stack) {
		// 1. A screen was opened (MinecraftClient.setScreen calls KeyBinding.unpressAll).
		if (hasFrame(stack, "net.minecraft.client.MinecraftClient", "setScreen")) {
			Screen screen = client.currentScreen;
			if (screen != null) {
				return new Trigger(Kind.SCREEN, screenDescription(screen));
			}
			return new Trigger(Kind.UNPRESS_ALL, null);
		}
		if (hasFrame(stack, "net.minecraft.client.option.KeyBinding", "unpressAll")) {
			return new Trigger(Kind.UNPRESS_ALL, null);
		}

		// 2. The physical forward key (or mouse button) was released.
		if (hasFrame(stack, "net.minecraft.client.Keyboard", "onKey")
				|| hasFrame(stack, "net.minecraft.client.Mouse", "onMouseButton")
				|| hasFrame(stack, "net.minecraft.client.option.KeyBinding", "updatePressedStates")) {
			return new Trigger(Kind.KEY_RELEASED, null);
		}

		// 3. Some other mod changed the key binding directly.
		String caller = firstForeignCaller(stack);
		if (caller != null) {
			return new Trigger(Kind.OTHER, caller);
		}
		return new Trigger(Kind.UNKNOWN, null);
	}

	private static String screenDescription(Screen screen) {
		String title = "";
		try {
			Text titleText = screen.getTitle();
			if (titleText != null) {
				title = titleText.getString();
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to read screen title", t);
		}
		String className = screen.getClass().getSimpleName();
		if (className == null || className.isEmpty()) {
			className = screen.getClass().getName();
		}
		if (title == null || title.isEmpty() || title.equals(className)) {
			return className;
		}
		return title + " / " + className;
	}

	private static boolean hasFrame(StackTraceElement[] stack, String className, String methodName) {
		for (StackTraceElement element : stack) {
			if (className.equals(element.getClassName()) && methodName.equals(element.getMethodName())) {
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

	private static DebuggedConfig.ForwardStateNotifyConfig config() {
		DebuggedConfig root = DebuggedConfig.get();
		return root != null ? root.forwardStateNotify : null;
	}

	// ------------------------------------------------------------------ trigger description

	enum Kind {
		KEY_RELEASED, SCREEN, UNPRESS_ALL, OTHER, UNKNOWN
	}

	record Trigger(Kind kind, String detail) {
		Text toText() {
			return switch (this.kind) {
				case KEY_RELEASED -> Text.translatable("debugging-12111.forwardState.source.keyReleased");
				case SCREEN -> Text.translatable("debugging-12111.forwardState.source.screen", String.valueOf(this.detail));
				case UNPRESS_ALL -> Text.translatable("debugging-12111.forwardState.source.unpressAll");
				case OTHER -> Text.translatable("debugging-12111.forwardState.source.other", String.valueOf(this.detail));
				case UNKNOWN -> Text.translatable("debugging-12111.forwardState.source.unknown");
			};
		}

		String english() {
			return switch (this.kind) {
				case KEY_RELEASED -> "forward key released";
				case SCREEN -> "screen opened (" + this.detail + ")";
				case UNPRESS_ALL -> "key bindings cleared (unpressAll)";
				case OTHER -> "other mod call (" + this.detail + ")";
				case UNKNOWN -> "unknown reason";
			};
		}
	}
}
