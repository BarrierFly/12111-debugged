package people.fly.client.forwardstate;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the forward-state interruption notification: registers the end-of-tick
 * delivery of queued chat messages and logs the active configuration.
 */
public final class ForwardStateNotifyClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/forwardstate");

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(ForwardStateNotifier::flushPendingChat);
		DebuggedConfig.ForwardStateNotifyConfig config = DebuggedConfig.get().forwardStateNotify;
		LOGGER.info("Forward state notifier {} (chatMessage={}, logReason={})",
				config != null && config.enabled ? "active" : "disabled",
				config != null && config.chatMessage,
				config != null && config.logReason);
	}
}
