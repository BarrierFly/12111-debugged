package people.fly.client.disconnectdebug;

import net.fabricmc.api.ClientModInitializer;
import people.fly.config.DebuggedConfig;

/**
 * Client initializer of the disconnect debug feature (disconnect signals and timing on the
 * disconnect screen).
 */
public final class DisconnectDebugClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DebuggedConfig.get();
	}
}
