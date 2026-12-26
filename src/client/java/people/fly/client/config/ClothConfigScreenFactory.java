package people.fly.client.config;

import com.fireworkmonitor.FireworkUseMonitor;
import java.util.Locale;
import java.util.Optional;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import people.fly.config.DebuggedConfig;

/**
 * Builds the optional Cloth Config screen for {@link DebuggedConfig}.
 *
 * <p>This class is only referenced (and therefore only loaded) from {@link ModMenuIntegration}
 * when the player actually opens the config screen, so Cloth Config stays a soft dependency.
 *
 * <p>To add a future feature: add its section to {@link DebuggedConfig} and append its toggle
 * (and options) here, mirroring the existing entries.
 */
final class ClothConfigScreenFactory {
	private ClothConfigScreenFactory() {
	}

	static Screen create(Screen parent) {
		// Edit a deep copy; the live config is only replaced when the player saves the screen.
		DebuggedConfig working = DebuggedConfig.get().copy();

		ConfigBuilder builder = ConfigBuilder.create()
				.setParentScreen(parent)
				.setTitle(Text.translatable("debugging-12111.config.title"))
				.setSavingRunnable(() -> DebuggedConfig.replace(working));

		ConfigEntryBuilder entries = builder.entryBuilder();

		ConfigCategory general = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.general"));
		general.addEntry(entries.startTextDescription(Text.translatable("debugging-12111.config.description")).build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entityRenderDebugger.enabled"),
						working.entityRenderDebugger.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.enabled.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entitySyncDebug.enabled"),
						working.entitySyncDebug.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entitySyncDebug.enabled.tooltip"))
				.setSaveConsumer(value -> working.entitySyncDebug.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.preventRequestForStoppedServer.enabled"),
						working.preventRequestForStoppedServer.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.preventRequestForStoppedServer.enabled.tooltip"))
				.setSaveConsumer(value -> working.preventRequestForStoppedServer.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.shaderFallback.enabled"),
						working.shaderFallback.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.shaderFallback.enabled.tooltip"))
				.setSaveConsumer(value -> working.shaderFallback.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.glErrorChat.enabled"),
						working.glErrorChat.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.glErrorChat.enabled.tooltip"))
				.setSaveConsumer(value -> working.glErrorChat.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.processDetails.enabled"),
						working.processDetails.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.processDetails.enabled.tooltip"))
				.setSaveConsumer(value -> working.processDetails.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.fireworkUseMonitor.enabled"),
						working.fireworkUseMonitor.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.fireworkUseMonitor.enabled.tooltip"))
				.setSaveConsumer(value -> working.fireworkUseMonitor.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.slotClickDebug.enabled"),
						working.slotClickDebug.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.slotClickDebug.enabled.tooltip"))
				.setSaveConsumer(value -> working.slotClickDebug.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.forwardStateNotify.enabled"),
						working.forwardStateNotify.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.forwardStateNotify.enabled.tooltip"))
				.setSaveConsumer(value -> working.forwardStateNotify.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.enabled"),
						working.litematicaEasyPlaceNotify.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.enabled.tooltip"))
				.setSaveConsumer(value -> working.litematicaEasyPlaceNotify.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.viaFabricAutoDebug.enabled"),
						working.viaFabricAutoDebug.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoDebug.enabled.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoDebug.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.viaFabricAutoWait.enabled"),
						working.viaFabricAutoWait.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoWait.enabled.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoWait.enabled = value)
				.build());
		general.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.disconnectDebug.enabled"),
						working.disconnectDebug.enabled)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.disconnectDebug.enabled.tooltip"))
				.setSaveConsumer(value -> working.disconnectDebug.enabled = value)
				.build());

		ConfigCategory erd = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.entityRenderDebugger"));
		erd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entityRenderDebugger.chatReports"),
						working.entityRenderDebugger.chatReports)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.chatReports.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.chatReports = value)
				.build());
		erd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entityRenderDebugger.logStackTraces"),
						working.entityRenderDebugger.logStackTraces)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.logStackTraces.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.logStackTraces = value)
				.build());
		erd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entityRenderDebugger.writeReports"),
						working.entityRenderDebugger.writeReports)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.writeReports.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.writeReports = value)
				.build());
		erd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.entityRenderDebugger.atlasStitchFallback"),
						working.entityRenderDebugger.atlasStitchFallback)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.atlasStitchFallback.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.atlasStitchFallback = value)
				.build());
		erd.addEntry(entries.startLongField(
						Text.translatable("debugging-12111.config.entityRenderDebugger.chatCooldownMs"),
						working.entityRenderDebugger.chatCooldownMs)
				.setDefaultValue(5000L)
				.setMin(0L)
				.setTooltip(Text.translatable("debugging-12111.config.entityRenderDebugger.chatCooldownMs.tooltip"))
				.setSaveConsumer(value -> working.entityRenderDebugger.chatCooldownMs = value)
				.build());

		ConfigCategory pd = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.processDetails"));
		pd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.processDetails.reloadDetails"),
						working.processDetails.reloadDetails)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.processDetails.reloadDetails.tooltip"))
				.setSaveConsumer(value -> working.processDetails.reloadDetails = value)
				.build());
		pd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.processDetails.worldSaveDetails"),
						working.processDetails.worldSaveDetails)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.processDetails.worldSaveDetails.tooltip"))
				.setSaveConsumer(value -> working.processDetails.worldSaveDetails = value)
				.build());
		pd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.processDetails.xaeroDetails"),
						working.processDetails.xaeroDetails)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.processDetails.xaeroDetails.tooltip"))
				.setSaveConsumer(value -> working.processDetails.xaeroDetails = value)
				.build());

		ConfigCategory fwm = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.fireworkUseMonitor"));
		fwm.addEntry(entries.startEnumSelector(
						Text.translatable("debugging-12111.config.fireworkUseMonitor.mode"),
						FireworkUseMonitor.Mode.class,
						FireworkUseMonitor.parseMode(working.fireworkUseMonitor.mode))
				.setDefaultValue(FireworkUseMonitor.Mode.QUIET)
				.setEnumNameProvider(mode -> Text.translatable(
						"debugging-12111.config.fireworkUseMonitor.mode." + mode.name().toLowerCase(Locale.ROOT)))
				.setTooltip(Text.translatable("debugging-12111.config.fireworkUseMonitor.mode.tooltip"))
				.setSaveConsumer(value -> working.fireworkUseMonitor.mode = value.name())
				.build());

		ConfigCategory scd = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.slotClickDebug"));
		scd.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.slotClickDebug.warnOnMismatch"),
						working.slotClickDebug.warnOnMismatch)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.slotClickDebug.warnOnMismatch.tooltip"))
				.setSaveConsumer(value -> working.slotClickDebug.warnOnMismatch = value)
				.build());
		scd.addEntry(entries.startLongField(
						Text.translatable("debugging-12111.config.slotClickDebug.highlightDurationMs"),
						working.slotClickDebug.highlightDurationMs)
				.setDefaultValue(DebuggedConfig.SlotClickDebugConfig.DEFAULT_HIGHLIGHT_DURATION_MS)
				.setMin(0L)
				.setMax(DebuggedConfig.SlotClickDebugConfig.MAX_HIGHLIGHT_DURATION_MS)
				.setTooltip(Text.translatable("debugging-12111.config.slotClickDebug.highlightDurationMs.tooltip"))
				.setSaveConsumer(value -> working.slotClickDebug.highlightDurationMs = value)
				.build());
		scd.addEntry(entries.startStrField(
						Text.translatable("debugging-12111.config.slotClickDebug.yellowColor"),
						working.slotClickDebug.yellowColor)
				.setDefaultValue(DebuggedConfig.SlotClickDebugConfig.DEFAULT_YELLOW_COLOR)
				.setErrorSupplier(value -> DebuggedConfig.SlotClickDebugConfig.isValidColor(value)
						? Optional.empty()
						: Optional.of(Text.translatable("debugging-12111.config.slotClickDebug.colorInvalid")))
				.setTooltip(Text.translatable("debugging-12111.config.slotClickDebug.yellowColor.tooltip"))
				.setSaveConsumer(value -> working.slotClickDebug.yellowColor = value)
				.build());
		scd.addEntry(entries.startStrField(
						Text.translatable("debugging-12111.config.slotClickDebug.greenColor"),
						working.slotClickDebug.greenColor)
				.setDefaultValue(DebuggedConfig.SlotClickDebugConfig.DEFAULT_GREEN_COLOR)
				.setErrorSupplier(value -> DebuggedConfig.SlotClickDebugConfig.isValidColor(value)
						? Optional.empty()
						: Optional.of(Text.translatable("debugging-12111.config.slotClickDebug.colorInvalid")))
				.setTooltip(Text.translatable("debugging-12111.config.slotClickDebug.greenColor.tooltip"))
				.setSaveConsumer(value -> working.slotClickDebug.greenColor = value)
				.build());

		ConfigCategory fsn = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.forwardStateNotify"));
		fsn.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.forwardStateNotify.chatMessage"),
						working.forwardStateNotify.chatMessage)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.forwardStateNotify.chatMessage.tooltip"))
				.setSaveConsumer(value -> working.forwardStateNotify.chatMessage = value)
				.build());
		fsn.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.forwardStateNotify.logReason"),
						working.forwardStateNotify.logReason)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.forwardStateNotify.logReason.tooltip"))
				.setSaveConsumer(value -> working.forwardStateNotify.logReason = value)
				.build());

		ConfigCategory lep = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.litematicaEasyPlaceNotify"));
		lep.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.chatMessage"),
						working.litematicaEasyPlaceNotify.chatMessage)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.chatMessage.tooltip"))
				.setSaveConsumer(value -> working.litematicaEasyPlaceNotify.chatMessage = value)
				.build());
		lep.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.logReason"),
						working.litematicaEasyPlaceNotify.logReason)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.litematicaEasyPlaceNotify.logReason.tooltip"))
				.setSaveConsumer(value -> working.litematicaEasyPlaceNotify.logReason = value)
				.build());

		ConfigCategory vfa = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.viaFabricAutoDebug"));
		vfa.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.viaFabricAutoDebug.appendToDisconnectScreen"),
						working.viaFabricAutoDebug.appendToDisconnectScreen)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoDebug.appendToDisconnectScreen.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoDebug.appendToDisconnectScreen = value)
				.build());
		vfa.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.viaFabricAutoDebug.chatMessage"),
						working.viaFabricAutoDebug.chatMessage)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoDebug.chatMessage.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoDebug.chatMessage = value)
				.build());
		vfa.addEntry(entries.startBooleanToggle(
						Text.translatable("debugging-12111.config.viaFabricAutoDebug.logMessage"),
						working.viaFabricAutoDebug.logMessage)
				.setDefaultValue(true)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoDebug.logMessage.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoDebug.logMessage = value)
				.build());
		vfa.addEntry(entries.startLongField(
						Text.translatable("debugging-12111.config.viaFabricAutoDebug.decisionTtlSeconds"),
						working.viaFabricAutoDebug.decisionTtlSeconds)
				.setDefaultValue(DebuggedConfig.ViaFabricAutoDebugConfig.DEFAULT_DECISION_TTL_SECONDS)
				.setMin(DebuggedConfig.ViaFabricAutoDebugConfig.MIN_DECISION_TTL_SECONDS)
				.setMax(DebuggedConfig.ViaFabricAutoDebugConfig.MAX_DECISION_TTL_SECONDS)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoDebug.decisionTtlSeconds.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoDebug.decisionTtlSeconds = value)
				.build());

		ConfigCategory vaw = builder.getOrCreateCategory(Text.translatable("debugging-12111.config.category.viaFabricAutoWait"));
		vaw.addEntry(entries.startLongField(
						Text.translatable("debugging-12111.config.viaFabricAutoWait.timeoutSeconds"),
						working.viaFabricAutoWait.timeoutSeconds)
				.setDefaultValue(DebuggedConfig.ViaFabricAutoWaitConfig.DEFAULT_TIMEOUT_SECONDS)
				.setMin(DebuggedConfig.ViaFabricAutoWaitConfig.MIN_TIMEOUT_SECONDS)
				.setMax(DebuggedConfig.ViaFabricAutoWaitConfig.MAX_TIMEOUT_SECONDS)
				.setTooltip(Text.translatable("debugging-12111.config.viaFabricAutoWait.timeoutSeconds.tooltip"))
				.setSaveConsumer(value -> working.viaFabricAutoWait.timeoutSeconds = value)
				.build());

		return builder.build();
	}
}
