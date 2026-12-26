package people.fly.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Unified configuration of the {@code debugging-12111} mod.
 *
 * <p>The whole configuration lives in {@code config/debugging-12111.json}. Every integrated
 * feature owns one section object (with an {@code enabled} switch and its own parameters).
 * Adding a new feature or option only requires adding a public field with a default value
 * to the matching section (or a new section field to {@link DebuggedConfig}); Gson fills in
 * the default for keys missing from an existing file, so old config files keep working and
 * unknown keys are ignored. The optional Cloth Config / ModMenu screen edits a deep copy
 * returned by {@link #copy()} and commits it with {@link #replace(DebuggedConfig)}.
 *
 * <p>Loading is fault tolerant: a missing file is created with defaults, an unreadable or
 * malformed file is backed up next to the original and replaced with defaults, and every
 * loaded value is normalised (e.g. {@code null} sections are recreated, negative cooldowns
 * are clamped).
 */
public final class DebuggedConfig {
	public static final String FILE_NAME = "debugging-12111.json";

	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private static volatile @Nullable DebuggedConfig instance;

	// ------------------------------------------------------------------ sections
	// Add future feature sections here (with a default value). Existing config files
	// automatically receive the default value for any missing section or field.

	public EntityRenderDebuggerConfig entityRenderDebugger = new EntityRenderDebuggerConfig();
	public EntitySyncDebugConfig entitySyncDebug = new EntitySyncDebugConfig();
	public FeatureConfig preventRequestForStoppedServer = new FeatureConfig();
	public FeatureConfig shaderFallback = new FeatureConfig();
	public FeatureConfig glErrorChat = new FeatureConfig();
	public ProcessDetailsConfig processDetails = new ProcessDetailsConfig();
	public FireworkUseMonitorConfig fireworkUseMonitor = new FireworkUseMonitorConfig();
	public SlotClickDebugConfig slotClickDebug = new SlotClickDebugConfig();
	public ForwardStateNotifyConfig forwardStateNotify = new ForwardStateNotifyConfig();
	public LitematicaEasyPlaceNotifyConfig litematicaEasyPlaceNotify = new LitematicaEasyPlaceNotifyConfig();
	public ViaFabricAutoDebugConfig viaFabricAutoDebug = new ViaFabricAutoDebugConfig();
	public ViaFabricAutoWaitConfig viaFabricAutoWait = new ViaFabricAutoWaitConfig();
	public DisconnectDebugConfig disconnectDebug = new DisconnectDebugConfig();

	// ------------------------------------------------------------------ access

	/** {@return the live configuration, loading it from disk on first use} */
	public static DebuggedConfig get() {
		DebuggedConfig current = instance;
		if (current == null) {
			synchronized (DebuggedConfig.class) {
				current = instance;
				if (current == null) {
					current = load();
				}
			}
		}
		return current;
	}

	/** {@return the path of the unified configuration file} */
	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	// ------------------------------------------------------------------ persistence

	/** Loads (or creates) the configuration file, normalises it and writes it back. */
	public static synchronized DebuggedConfig load() {
		Path path = path();
		DebuggedConfig config = new DebuggedConfig();

		if (Files.isRegularFile(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				@Nullable DebuggedConfig loaded = GSON.fromJson(reader, DebuggedConfig.class);
				if (loaded != null) {
					config = loaded;
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to read config {}, backing it up and using defaults", path, e);
				backupCorrupt(path, e);
			}
		}

		config.normalize();
		instance = config;
		save();
		return config;
	}

	/** Writes the live configuration to disk. Never throws. */
	public static synchronized void save() {
		DebuggedConfig config = instance;
		if (config == null) {
			return;
		}
		config.normalize();
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			Path tmp = path.resolveSibling(FILE_NAME + ".tmp");
			Files.writeString(tmp, GSON.toJson(config), StandardCharsets.UTF_8);
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicUnsupported) {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to write config {}", path, e);
		}
	}

	/** Replaces the live configuration with {@code newConfig}, normalises it and saves it. */
	public static synchronized void replace(DebuggedConfig newConfig) {
		newConfig.normalize();
		instance = newConfig;
		save();
	}

	private static void backupCorrupt(Path path, Exception cause) {
		try {
			Path backup = path.resolveSibling(FILE_NAME + ".corrupt");
			Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
			LOGGER.warn("Broken config backed up to {}", backup);
		} catch (Exception backupFailure) {
			LOGGER.warn("Could not back up broken config {}", path, backupFailure);
		}
		if (cause instanceof JsonParseException) {
			LOGGER.warn("Config {} is not valid JSON; defaults were written instead", path);
		}
	}

	// ------------------------------------------------------------------ helpers

	/** {@return a deep copy of this configuration, used as the working copy of the config screen} */
	public DebuggedConfig copy() {
		normalize();
		@Nullable DebuggedConfig copied = GSON.fromJson(GSON.toJson(this), DebuggedConfig.class);
		DebuggedConfig result = copied != null ? copied : new DebuggedConfig();
		result.normalize();
		return result;
	}

	/** Repairs invalid or missing values in place. */
	public void normalize() {
		if (this.entityRenderDebugger == null) {
			this.entityRenderDebugger = new EntityRenderDebuggerConfig();
		}
		if (this.entitySyncDebug == null) {
			this.entitySyncDebug = new EntitySyncDebugConfig();
		}
		if (this.preventRequestForStoppedServer == null) {
			this.preventRequestForStoppedServer = new FeatureConfig();
		}
		if (this.shaderFallback == null) {
			this.shaderFallback = new FeatureConfig();
		}
		if (this.glErrorChat == null) {
			this.glErrorChat = new FeatureConfig();
		}
		if (this.processDetails == null) {
			this.processDetails = new ProcessDetailsConfig();
		}
		if (this.fireworkUseMonitor == null) {
			this.fireworkUseMonitor = new FireworkUseMonitorConfig();
		}
		if (this.slotClickDebug == null) {
			this.slotClickDebug = new SlotClickDebugConfig();
		}
		if (this.forwardStateNotify == null) {
			this.forwardStateNotify = new ForwardStateNotifyConfig();
		}
		if (this.litematicaEasyPlaceNotify == null) {
			this.litematicaEasyPlaceNotify = new LitematicaEasyPlaceNotifyConfig();
		}
		if (this.viaFabricAutoDebug == null) {
			this.viaFabricAutoDebug = new ViaFabricAutoDebugConfig();
		}
		if (this.viaFabricAutoWait == null) {
			this.viaFabricAutoWait = new ViaFabricAutoWaitConfig();
		}
		if (this.disconnectDebug == null) {
			this.disconnectDebug = new DisconnectDebugConfig();
		}
		this.entityRenderDebugger.normalize();
		this.processDetails.normalize();
		this.fireworkUseMonitor.normalize();
		this.slotClickDebug.normalize();
		this.forwardStateNotify.normalize();
		this.litematicaEasyPlaceNotify.normalize();
		this.viaFabricAutoDebug.normalize();
		this.viaFabricAutoWait.normalize();
		this.disconnectDebug.normalize();
	}

	@Override
	public String toString() {
		return "DebuggedConfig{entityRenderDebugger=" + entityRenderDebugger
				+ ", entitySyncDebug=" + entitySyncDebug.enabled
				+ ", preventRequestForStoppedServer=" + preventRequestForStoppedServer.enabled
				+ ", shaderFallback=" + shaderFallback.enabled
				+ ", glErrorChat=" + glErrorChat.enabled
				+ ", processDetails=" + processDetails
				+ ", fireworkUseMonitor=" + fireworkUseMonitor
				+ ", slotClickDebug=" + slotClickDebug
				+ ", forwardStateNotify=" + forwardStateNotify
				+ ", litematicaEasyPlaceNotify=" + litematicaEasyPlaceNotify
				+ ", viaFabricAutoDebug=" + viaFabricAutoDebug
				+ ", viaFabricAutoWait=" + viaFabricAutoWait
				+ ", disconnectDebug=" + disconnectDebug + "}";
	}

	// ------------------------------------------------------------------ section types

	/** Common switch of every integrated feature. */
	public static class FeatureConfig {
		public boolean enabled = true;

		public FeatureConfig copy() {
			FeatureConfig copy = new FeatureConfig();
			copy.enabled = this.enabled;
			return copy;
		}
	}

	/** Options of the entity render debugger (formerly {@code entity_render_debugger.json}). */
	public static final class EntityRenderDebuggerConfig extends FeatureConfig {
		public boolean chatReports = true;
		public boolean logStackTraces = true;
		public boolean writeReports = true;
		public boolean atlasStitchFallback = true;
		public long chatCooldownMs = 5000L;

		@Override
		public EntityRenderDebuggerConfig copy() {
			EntityRenderDebuggerConfig copy = new EntityRenderDebuggerConfig();
			copy.enabled = this.enabled;
			copy.chatReports = this.chatReports;
			copy.logStackTraces = this.logStackTraces;
			copy.writeReports = this.writeReports;
			copy.atlasStitchFallback = this.atlasStitchFallback;
			copy.chatCooldownMs = this.chatCooldownMs;
			return copy;
		}

		public void normalize() {
			if (this.chatCooldownMs < 0L) {
				this.chatCooldownMs = 0L;
			}
		}

		@Override
		public String toString() {
			return "Config{enabled=" + enabled + ", chatReports=" + chatReports + ", logStackTraces=" + logStackTraces
					+ ", writeReports=" + writeReports + ", atlasStitchFallback=" + atlasStitchFallback
					+ ", chatCooldownMs=" + chatCooldownMs + "}";
		}
	}

	/** Options of the entity sync debugger (formerly always active in singleplayer). */
	public static final class EntitySyncDebugConfig extends FeatureConfig {
	}

	/** Options of process-details (reload/world-save/Xaero loading details). */
	public static final class ProcessDetailsConfig extends FeatureConfig {
		public boolean reloadDetails = true;
		public boolean worldSaveDetails = true;
		public boolean xaeroDetails = true;

		@Override
		public ProcessDetailsConfig copy() {
			ProcessDetailsConfig copy = new ProcessDetailsConfig();
			copy.enabled = this.enabled;
			copy.reloadDetails = this.reloadDetails;
			copy.worldSaveDetails = this.worldSaveDetails;
			copy.xaeroDetails = this.xaeroDetails;
			return copy;
		}

		public void normalize() {
		}

		@Override
		public String toString() {
			return "ProcessDetailsConfig{enabled=" + enabled + ", reloadDetails=" + reloadDetails
					+ ", worldSaveDetails=" + worldSaveDetails + ", xaeroDetails=" + xaeroDetails + "}";
		}
	}

	/** Options of firework-use-monitor. */
	public static final class FireworkUseMonitorConfig extends FeatureConfig {
		public static final String MODE_QUIET = "QUIET";
		public static final String MODE_NETWORK = "NETWORK";
		public static final String MODE_ALL = "ALL";

		public String mode = MODE_QUIET;

		@Override
		public FireworkUseMonitorConfig copy() {
			FireworkUseMonitorConfig copy = new FireworkUseMonitorConfig();
			copy.enabled = this.enabled;
			copy.mode = this.mode;
			return copy;
		}

		public void normalize() {
			String normalized = this.mode == null ? MODE_QUIET : this.mode.trim().toUpperCase(Locale.ROOT);
			if (!normalized.equals(MODE_NETWORK) && !normalized.equals(MODE_ALL)) {
				normalized = MODE_QUIET;
			}
			this.mode = normalized;
		}

		@Override
		public String toString() {
			return "FireworkUseMonitorConfig{enabled=" + enabled + ", mode=" + mode + "}";
		}
	}

	/**
	 * Options of the inventory slot click/pickup highlight and mismatch warning feature.
	 *
	 * <p>Colors are stored as {@code #AARRGGBB} strings so they stay readable in the JSON file and
	 * can be edited in the optional Cloth Config screen. {@link #parseColor(String, int)} also
	 * accepts {@code #RRGGBB}, {@code 0xAARRGGBB}, {@code 0xRRGGBB} and bare 6/8 digit hex values;
	 * {@link #normalize()} rewrites invalid values back to the defaults in canonical form.</p>
	 */
	public static final class SlotClickDebugConfig extends FeatureConfig {
		public static final int DEFAULT_YELLOW_ARGB = 0xFFFFFF00;
		public static final int DEFAULT_GREEN_ARGB = 0xFF00FF00;
		public static final String DEFAULT_YELLOW_COLOR = "#FFFFFF00";
		public static final String DEFAULT_GREEN_COLOR = "#FF00FF00";
		public static final long DEFAULT_HIGHLIGHT_DURATION_MS = 100L;
		public static final long MAX_HIGHLIGHT_DURATION_MS = 60000L;

		public String yellowColor = DEFAULT_YELLOW_COLOR;
		public String greenColor = DEFAULT_GREEN_COLOR;
		public long highlightDurationMs = DEFAULT_HIGHLIGHT_DURATION_MS;
		public boolean warnOnMismatch = true;

		@Override
		public SlotClickDebugConfig copy() {
			SlotClickDebugConfig copy = new SlotClickDebugConfig();
			copy.enabled = this.enabled;
			copy.yellowColor = this.yellowColor;
			copy.greenColor = this.greenColor;
			copy.highlightDurationMs = this.highlightDurationMs;
			copy.warnOnMismatch = this.warnOnMismatch;
			return copy;
		}

		public void normalize() {
			this.yellowColor = normalizeColor(this.yellowColor, DEFAULT_YELLOW_ARGB);
			this.greenColor = normalizeColor(this.greenColor, DEFAULT_GREEN_ARGB);
			if (this.highlightDurationMs < 0L) {
				this.highlightDurationMs = 0L;
			} else if (this.highlightDurationMs > MAX_HIGHLIGHT_DURATION_MS) {
				this.highlightDurationMs = MAX_HIGHLIGHT_DURATION_MS;
			}
		}

		/** {@return the parsed yellow highlight color as ARGB, falling back to the default} */
		public int yellowColorArgb() {
			return parseColor(this.yellowColor, DEFAULT_YELLOW_ARGB);
		}

		/** {@return the parsed green highlight color as ARGB, falling back to the default} */
		public int greenColorArgb() {
			return parseColor(this.greenColor, DEFAULT_GREEN_ARGB);
		}

		/** {@return the parsed ARGB color, or {@code fallback} when {@code value} cannot be parsed} */
		public static int parseColor(@Nullable String value, int fallback) {
			Integer parsed = tryParseColor(value);
			return parsed != null ? parsed : fallback;
		}

		/** {@return whether {@code value} is a color accepted by {@link #parseColor(String, int)}} */
		public static boolean isValidColor(@Nullable String value) {
			return tryParseColor(value) != null;
		}

		private static @Nullable Integer tryParseColor(@Nullable String value) {
			if (value == null) {
				return null;
			}
			String text = value.trim();
			if (text.isEmpty()) {
				return null;
			}
			if (text.startsWith("#")) {
				text = text.substring(1);
			} else if (text.regionMatches(true, 0, "0x", 0, 2)) {
				text = text.substring(2);
			}
			text = text.replace("_", "").replace(" ", "");
			if (text.length() != 6 && text.length() != 8) {
				return null;
			}
			try {
				int parsed = Integer.parseUnsignedInt(text, 16);
				return text.length() == 6 ? (0xFF000000 | parsed) : parsed;
			} catch (NumberFormatException e) {
				return null;
			}
		}

		private static String normalizeColor(@Nullable String value, int fallback) {
			int argb = parseColor(value, fallback);
			return String.format(Locale.ROOT, "#%08X", argb);
		}

		@Override
		public String toString() {
			return "SlotClickDebugConfig{enabled=" + enabled + ", yellowColor=" + yellowColor
					+ ", greenColor=" + greenColor + ", highlightDurationMs=" + highlightDurationMs
					+ ", warnOnMismatch=" + warnOnMismatch + "}";
		}
	}

	/**
	 * Options of the forward-state interruption notification: reports when the vanilla forward
	 * key binding changes from pressed to not pressed (the player released it, a screen cleared
	 * the key bindings, or another mod changed it), together with the keys held at that moment.
	 * Being blocked by blocks or entities does not change the key binding and is not reported.
	 */
	public static final class ForwardStateNotifyConfig extends FeatureConfig {
		public boolean chatMessage = true;
		public boolean logReason = true;

		@Override
		public ForwardStateNotifyConfig copy() {
			ForwardStateNotifyConfig copy = new ForwardStateNotifyConfig();
			copy.enabled = this.enabled;
			copy.chatMessage = this.chatMessage;
			copy.logReason = this.logReason;
			return copy;
		}

		public void normalize() {
		}

		@Override
		public String toString() {
			return "ForwardStateNotifyConfig{enabled=" + enabled + ", chatMessage=" + chatMessage
					+ ", logReason=" + logReason + "}";
		}
	}

	/**
	 * Options of the optional Litematica easy-place-mode trigger notification: when Litematica's
	 * {@code easyPlaceMode} config changes from {@code false} to {@code true}, report which source
	 * triggered the change (hotkey, config GUI, config file load or another mod).
	 */
	public static final class LitematicaEasyPlaceNotifyConfig extends FeatureConfig {
		public boolean chatMessage = true;
		public boolean logReason = true;

		@Override
		public LitematicaEasyPlaceNotifyConfig copy() {
			LitematicaEasyPlaceNotifyConfig copy = new LitematicaEasyPlaceNotifyConfig();
			copy.enabled = this.enabled;
			copy.chatMessage = this.chatMessage;
			copy.logReason = this.logReason;
			return copy;
		}

		public void normalize() {
		}

		@Override
		public String toString() {
			return "LitematicaEasyPlaceNotifyConfig{enabled=" + enabled + ", chatMessage=" + chatMessage
					+ ", logReason=" + logReason + "}";
		}
	}

	/**
	 * Options of the optional ViaFabric auto-mode version mismatch diagnostics: remembers the most
	 * recent client-side auto-mode version decision of ViaFabric and reports it (disconnect screen,
	 * chat and log) when the server rejects the connection with a version-mismatch message.
	 */
	public static final class ViaFabricAutoDebugConfig extends FeatureConfig {
		public static final long DEFAULT_DECISION_TTL_SECONDS = 120L;
		public static final long MIN_DECISION_TTL_SECONDS = 5L;
		public static final long MAX_DECISION_TTL_SECONDS = 3600L;

		public boolean appendToDisconnectScreen = true;
		public boolean chatMessage = true;
		public boolean logMessage = true;
		public long decisionTtlSeconds = DEFAULT_DECISION_TTL_SECONDS;

		@Override
		public ViaFabricAutoDebugConfig copy() {
			ViaFabricAutoDebugConfig copy = new ViaFabricAutoDebugConfig();
			copy.enabled = this.enabled;
			copy.appendToDisconnectScreen = this.appendToDisconnectScreen;
			copy.chatMessage = this.chatMessage;
			copy.logMessage = this.logMessage;
			copy.decisionTtlSeconds = this.decisionTtlSeconds;
			return copy;
		}

		public void normalize() {
			if (this.decisionTtlSeconds < MIN_DECISION_TTL_SECONDS) {
				this.decisionTtlSeconds = MIN_DECISION_TTL_SECONDS;
			} else if (this.decisionTtlSeconds > MAX_DECISION_TTL_SECONDS) {
				this.decisionTtlSeconds = MAX_DECISION_TTL_SECONDS;
			}
		}

		@Override
		public String toString() {
			return "ViaFabricAutoDebugConfig{enabled=" + enabled + ", appendToDisconnectScreen="
					+ appendToDisconnectScreen + ", chatMessage=" + chatMessage + ", logMessage=" + logMessage
					+ ", decisionTtlSeconds=" + decisionTtlSeconds + "}";
		}
	}

	/**
	 * Options of the optional ViaFabric auto-mode detection wait feature: when ViaFabric asks for
	 * the auto-detected server version before the detection future has completed, show a waiting
	 * notice on the connecting screen and wait (up to {@code timeoutSeconds}) for the detection to
	 * finish instead of immediately using {@code null}. After a timeout the original fallback
	 * behaviour (treating the result as absent) is kept.
	 */
	public static final class ViaFabricAutoWaitConfig extends FeatureConfig {
		public static final long DEFAULT_TIMEOUT_SECONDS = 60L;
		public static final long MIN_TIMEOUT_SECONDS = 1L;
		public static final long MAX_TIMEOUT_SECONDS = 300L;

		public long timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;

		@Override
		public ViaFabricAutoWaitConfig copy() {
			ViaFabricAutoWaitConfig copy = new ViaFabricAutoWaitConfig();
			copy.enabled = this.enabled;
			copy.timeoutSeconds = this.timeoutSeconds;
			return copy;
		}

		public void normalize() {
			if (this.timeoutSeconds < MIN_TIMEOUT_SECONDS) {
				this.timeoutSeconds = MIN_TIMEOUT_SECONDS;
			} else if (this.timeoutSeconds > MAX_TIMEOUT_SECONDS) {
				this.timeoutSeconds = MAX_TIMEOUT_SECONDS;
			}
		}

		@Override
		public String toString() {
			return "ViaFabricAutoWaitConfig{enabled=" + enabled + ", timeoutSeconds=" + timeoutSeconds + "}";
		}
	}

	/** Options of the disconnect debug feature (disconnect signals and timing on the disconnect screen). */
	public static final class DisconnectDebugConfig extends FeatureConfig {
		@Override
		public DisconnectDebugConfig copy() {
			DisconnectDebugConfig copy = new DisconnectDebugConfig();
			copy.enabled = this.enabled;
			return copy;
		}

		public void normalize() {
		}

		@Override
		public String toString() {
			return "DisconnectDebugConfig{enabled=" + enabled + "}";
		}
	}
}
