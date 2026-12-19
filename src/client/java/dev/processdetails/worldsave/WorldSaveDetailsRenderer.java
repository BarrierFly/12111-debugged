package dev.processdetails.worldsave;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import dev.processdetails.TextLayout;
import people.fly.config.DebuggedConfig;

/**
 * Draws world-save progress details under the vanilla "Saving world" message
 * shown while the integrated server shuts down.
 */
public final class WorldSaveDetailsRenderer {
	private static final int MESSAGE_TEXT_GAP = 20;
	private static final int LINE_SPACING = 1;
	private static final int COLOR = 0xFFFFFFFF;
	private static final int SECTION_GAP = 4;
	private static final int MAX_DAEMON_LINES = 12;

	private WorldSaveDetailsRenderer() {
	}

	public static void render(DrawContext graphics) {
		DebuggedConfig.ProcessDetailsConfig config = DebuggedConfig.get().processDetails;
		if (!config.enabled || !config.worldSaveDetails) {
			return;
		}
		if (!WorldSaveTracker.isActive()) {
			return;
		}

		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		int y = graphics.getScaledWindowHeight() / 2 + MESSAGE_TEXT_GAP;

		String elapsed = String.format(Locale.ROOT, "%.1fs", WorldSaveTracker.getElapsedMillis() / 1000.0F);
		Text mainLine = Text.translatable(
				"process-details.save.line.main",
				WorldSaveTracker.getPercent(),
				elapsed
		);

		String dimension = WorldSaveTracker.getCurrentDimension();
		if (dimension == null) {
			dimension = "-";
		}
		int chunksTotal = WorldSaveTracker.getChunksTotal();
		String chunksLine = WorldSaveTracker.getChunksSaved() + (chunksTotal >= 0 ? "/" + chunksTotal : "");
		Text detailLine = Text.translatable(
				"process-details.save.line.detail",
				dimension,
				chunksLine,
				WorldSaveTracker.getCurrentDimensionIndex(),
				WorldSaveTracker.getDimensionsTotal()
		);

		List<TextLayout.Line> lines = new ArrayList<>();
		lines.add(new TextLayout.Line(mainLine, COLOR));
		lines.add(new TextLayout.Line(detailLine, COLOR));
		appendWaitingLine(lines);
		appendDaemonLines(lines);
		TextLayout.drawCenteredBlock(graphics, font, y, LINE_SPACING, lines);
	}

	private static void appendWaitingLine(List<TextLayout.Line> lines) {
		ShutdownStageTracker.Stage stage = ShutdownStageTracker.current();
		if (stage == null) {
			return;
		}
		String elapsed = String.format(Locale.ROOT, "%.1fs", stage.elapsedMillis() / 1000.0F);
		Text stageName = Text.translatable(stage.key());
		Text line = stage.frame() != null
				? Text.translatable("process-details.save.wait.line.detail", stageName, stage.frame(), elapsed)
				: Text.translatable("process-details.save.wait.line", stageName, elapsed);
		lines.add(new TextLayout.Line(line, COLOR).gapBefore(SECTION_GAP));
	}

	private static void appendDaemonLines(List<TextLayout.Line> lines) {
		List<DaemonThreads.Entry> daemons = DaemonThreads.current().daemons();
		lines.add(new TextLayout.Line(
				Text.translatable("process-details.save.daemons", daemons.size()),
				COLOR
		).gapBefore(SECTION_GAP));
		int shown = Math.min(daemons.size(), MAX_DAEMON_LINES);
		for (int i = 0; i < shown; i++) {
			DaemonThreads.Entry daemon = daemons.get(i);
			lines.add(new TextLayout.Line(Text.translatable(
					"process-details.save.daemon.item",
					daemon.name(),
					stateText(daemon.state()),
					formatUptime(DaemonThreads.uptimeMillis(daemon))
			), COLOR));
		}
		if (daemons.size() > shown) {
			lines.add(new TextLayout.Line(Text.translatable(
					"process-details.save.daemons.more",
					daemons.size() - shown
			), COLOR));
		}
	}

	private static Text stateText(Thread.State state) {
		return Text.translatableWithFallback(
				"process-details.save.daemon.state." + state.name().toLowerCase(Locale.ROOT),
				state.name()
		);
	}

	private static String formatUptime(long millis) {
		if (millis < 60_000L) {
			return String.format(Locale.ROOT, "%.1fs", millis / 1000.0F);
		}
		long totalSeconds = millis / 1000L;
		long hours = totalSeconds / 3600L;
		long minutes = totalSeconds % 3600L / 60L;
		long seconds = totalSeconds % 60L;
		if (hours > 0) {
			return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
		}
		return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
	}
}
