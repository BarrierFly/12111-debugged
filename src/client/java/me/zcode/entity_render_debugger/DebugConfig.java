package me.zcode.entity_render_debugger;

import people.fly.config.DebuggedConfig;

/**
 * Configuration facade of the entity render debugger.
 *
 * <p>The options are no longer stored in a separate {@code entity_render_debugger.json};
 * they are read live from the unified configuration ({@code config/debugging-12111.json},
 * section {@code entityRenderDebugger}), so changes made in the config screen take effect
 * immediately.
 */
public final class DebugConfig {
	private DebugConfig() {
	}

	private static DebuggedConfig.EntityRenderDebuggerConfig cfg() {
		return DebuggedConfig.get().entityRenderDebugger;
	}

	public static boolean isEnabled() {
		return cfg().enabled;
	}

	public static boolean chatReports() {
		return cfg().chatReports;
	}

	public static boolean logStackTraces() {
		return cfg().logStackTraces;
	}

	public static boolean writeReports() {
		return cfg().writeReports;
	}

	public static boolean atlasStitchFallback() {
		return cfg().atlasStitchFallback;
	}

	public static long chatCooldownMs() {
		return cfg().chatCooldownMs;
	}

	public static String describe() {
		return cfg().toString();
	}
}
