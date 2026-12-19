package dev.processdetails;

import dev.processdetails.worldsave.DaemonThreads;
import dev.processdetails.xaero.LoadingWatchdog;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

public class ProcessDetails implements ClientModInitializer {
	public static final String MOD_ID = "process-details";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		DebuggedConfig.ProcessDetailsConfig config = DebuggedConfig.get().processDetails;
		if (config.enabled && config.worldSaveDetails) {
			DaemonThreads.sample();
		}
		boolean xaero = FabricLoader.getInstance().isModLoaded("xaeroworldmap");
		if (xaero) {
			LoadingWatchdog.start();
		}
		LOGGER.info("Process Details initialized (enabled={}, reloadDetails={}, worldSaveDetails={}, Xaero's World Map: {})",
				config.enabled, config.reloadDetails, config.worldSaveDetails,
				xaero ? (config.enabled && config.xaeroDetails
						? "present, detailed map loading screen enabled"
						: "present, detailed map loading screen disabled")
						: "absent, map loading features disabled");
	}
}
