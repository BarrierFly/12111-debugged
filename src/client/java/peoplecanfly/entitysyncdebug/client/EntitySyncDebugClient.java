package peoplecanfly.entitysyncdebug.client;

import net.fabricmc.api.ClientModInitializer;

import peoplecanfly.entitysyncdebug.EntitySyncDebug;
import people.fly.config.DebuggedConfig;

public class EntitySyncDebugClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Listeners and the command are always registered; the runtime handlers check the
		// unified config switch (entitySyncDebug.enabled) on every use, so the feature can be
		// toggled live from the config screen.
		EntitySyncChecker.initialize();
		EntitySyncCountCommand.register();
		EntitySyncDebug.LOGGER.info("Entity sync debug initialized (enabled={}); singleplayer entity synchronization is checked once per second when enabled",
				DebuggedConfig.get().entitySyncDebug.enabled);
	}
}
