package people.fly.client.slotdebug;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the inventory slot click debugger: registers the end-of-tick cleanup
 * (screen switches / world changes) and logs the active configuration.
 */
public final class SlotClickDebugClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/slotclick");

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(SlotClickDebug::onClientTick);
		DebuggedConfig.SlotClickDebugConfig config = DebuggedConfig.get().slotClickDebug;
		LOGGER.info("Slot click debug {} (yellow={}, green={}, highlightDurationMs={}, warnOnMismatch={})",
				config != null && config.enabled ? "active" : "disabled",
				config != null ? config.yellowColor : "?",
				config != null ? config.greenColor : "?",
				config != null ? config.highlightDurationMs : 0L,
				config != null && config.warnOnMismatch);
	}
}
