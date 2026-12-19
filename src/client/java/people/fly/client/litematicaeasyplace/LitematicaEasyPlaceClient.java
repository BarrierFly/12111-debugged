package people.fly.client.litematicaeasyplace;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the optional Litematica easy-place trigger notification.
 *
 * <p>The {@code ConfigBooleanMixin} itself is only applied by {@code LitematicaEasyPlaceMixinPlugin}
 * when Litematica (and malilib) is installed. This initializer registers the tick hook that delivers
 * notifications which could not be shown at the moment of the change (for example when the config
 * file is loaded during startup, before a player exists).</p>
 */
public final class LitematicaEasyPlaceClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/litematicaeasyplace");

	@Override
	public void onInitializeClient() {
		boolean litematicaPresent = FabricLoader.getInstance().isModLoaded("litematica");
		if (litematicaPresent) {
			ClientTickEvents.END_CLIENT_TICK.register(LitematicaEasyPlaceNotifier::flushPendingChat);
		}

		DebuggedConfig.LitematicaEasyPlaceNotifyConfig config = DebuggedConfig.get().litematicaEasyPlaceNotify;
		LOGGER.info("Litematica easy place notifier {} (litematica present={}, chatMessage={}, logReason={})",
				config != null && config.enabled ? "active" : "disabled",
				litematicaPresent,
				config != null && config.chatMessage,
				config != null && config.logReason);
	}
}
