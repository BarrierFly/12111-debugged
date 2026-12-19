package people.fly;

import net.fabricmc.api.ModInitializer;

import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;
import com.fireworkmonitor.FireworkUseMonitor;

public class OneTwoOneOneOneDebugged implements ModInitializer {
	public static final String MOD_ID = "debugging-12111";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Load (or create) the unified config early so every module sees the same instance.
		// The optional config screen edits and saves this same file.
		DebuggedConfig config = DebuggedConfig.get();
		LOGGER.info("debugging-12111 initialized: {}", config);

		// Firework use monitor (server-side spawn source detection + client-side observer)
		new FireworkUseMonitor().onInitialize();
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
}
