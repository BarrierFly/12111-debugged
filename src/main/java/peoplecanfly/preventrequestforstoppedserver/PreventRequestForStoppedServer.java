package peoplecanfly.preventrequestforstoppedserver;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

public class PreventRequestForStoppedServer implements ModInitializer {
	public static final String MOD_ID = "prevent-request-for-stopped-server";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Prevent Request for Stopped Server initialized (enabled={})",
				DebuggedConfig.get().preventRequestForStoppedServer.enabled);
	}
}
