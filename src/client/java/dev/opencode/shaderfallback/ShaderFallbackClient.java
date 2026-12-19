package dev.opencode.shaderfallback;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;

public final class ShaderFallbackClient implements ClientModInitializer {
	public static final String MOD_ID = "shader_fallback";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		LOGGER.info("shader_fallback: ready (enabled={}), broken resource pack shaders will fall back to the vanilla ones when enabled",
				DebuggedConfig.get().shaderFallback.enabled);
	}
}
