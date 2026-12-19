package people.fly.client.viafabricaoutodebug;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the optional ViaFabric auto-mode version mismatch diagnostics.
 *
 * <p>The ViaFabric / ViaVersion mixins are only applied by {@code ViaFabricAutoDebugMixinPlugin}
 * when ViaFabric and ViaVersion are installed. This initializer registers the tick hook that
 * delivers queued chat diagnostics once the player is back in a world (the chat HUD is cleared on
 * disconnect and no player exists during login/config disconnects).</p>
 */
public final class ViaFabricAutoDebugClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/viafabric");

	@Override
	public void onInitializeClient() {
		FabricLoader loader = FabricLoader.getInstance();
		boolean viaFabricPresent = loader.isModLoaded("viafabric") || loader.isModLoaded("viafabric-mc12111");
		if (viaFabricPresent) {
			ClientTickEvents.END_CLIENT_TICK.register(ViaFabricAutoDebug::flushPendingChat);
		}

		DebuggedConfig.ViaFabricAutoDebugConfig config = DebuggedConfig.get().viaFabricAutoDebug;
		LOGGER.info("ViaFabric auto-mode diagnostics {} (viafabric present={}, viafabric-mc12111={}, viaversion={}, screen={}, chat={}, log={}, ttlSeconds={})",
				config != null && config.enabled ? "active" : "disabled",
				loader.isModLoaded("viafabric"),
				loader.isModLoaded("viafabric-mc12111"),
				loader.isModLoaded("viaversion"),
				config != null && config.appendToDisconnectScreen,
				config != null && config.chatMessage,
				config != null && config.logMessage,
				config != null ? config.decisionTtlSeconds : 0L);
	}
}
