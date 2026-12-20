package people.fly.client.viafabricautowait;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the optional ViaFabric auto-mode detection wait feature. The actual hook
 * lives in {@code AbstractFabricVersionProviderMixin} (the redirect around the provider's
 * {@code getNow(null)} call), which calls {@link ViaFabricAutoWait#resolve}.
 */
public final class ViaFabricAutoWaitClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/viafabric");

	@Override
	public void onInitializeClient() {
		FabricLoader loader = FabricLoader.getInstance();
		boolean viaFabricPresent = loader.isModLoaded("viafabric") || loader.isModLoaded("viafabric-mc12111");
		DebuggedConfig.ViaFabricAutoWaitConfig config = DebuggedConfig.get().viaFabricAutoWait;
		LOGGER.info("ViaFabric auto-mode detection wait {} (viafabric present={}, timeoutSeconds={})",
				config != null && config.enabled && viaFabricPresent ? "active" : "disabled",
				viaFabricPresent,
				config != null ? config.timeoutSeconds : 0L);
	}
}
