package people.fly.client.disconnectdebug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class DisconnectDetailsRenderer {
	public static final int COLOR_HEADER = 0xFFFFFF55;
	public static final int COLOR_TEXT = 0xFFE0E0E0;
	public static final int COLOR_LATE = 0xFF55FF55;
	public static final int COLOR_TIMING = 0xFFAAFFFF;
	public static final int COLOR_PANEL = 0x80000000;

	private static final String KEY_PREFIX = "debugging-12111.disconnectDebug.";
	private static final int PADDING = 6;
	private static final int LINE_SPACING = 2;
	private static final int BLOCK_GAP = 10;

	private DisconnectDetailsRenderer() {
	}

	private record Line(OrderedText text, int color) {
	}

	private record Block(List<Line> lines, int height) {
	}

	public record Layout(int contentHeight, int maxScroll) {
	}

	public static Layout render(DrawContext context, TextRenderer font, DisconnectTrace trace, int x, int y, int width,
			int height, int scrollOffset, boolean timingsFrozen) {
		if (context == null || font == null || trace == null || width <= 0 || height <= 0) {
			return new Layout(0, 0);
		}
		int innerWidth = Math.max(1, width - 2 * PADDING);
		Block signals = buildSignalsBlock(font, trace, timingsFrozen, innerWidth);
		Block timings = buildTimingsBlock(font, trace, innerWidth);
		int contentHeight = signals.height() + BLOCK_GAP + timings.height();
		int maxScroll = Math.max(0, contentHeight - height);
		int clipBottom = y + height;
		context.enableScissor(x, y, x + width, clipBottom);
		try {
			drawBlock(context, font, x, y, width, y, clipBottom, signals, scrollOffset);
			drawBlock(context, font, x, y + signals.height() + BLOCK_GAP, width, y, clipBottom, timings,
					scrollOffset);
		} finally {
			context.disableScissor();
		}
		return new Layout(contentHeight, maxScroll);
	}

	private static Block buildSignalsBlock(TextRenderer font, DisconnectTrace trace, boolean timingsFrozen,
			int innerWidth) {
		List<Line> lines = new ArrayList<>();
		addWrapped(lines, font, Text.translatable(KEY_PREFIX + "header.signals"), COLOR_HEADER, innerWidth);
		long frozenAt = trace.frozenAtNanos();
		boolean frozen = timingsFrozen && frozenAt != 0L;
		long first = trace.firstEventNanos();
		List<SignalEntry> signals = trace.signalsSnapshot();
		if (signals.isEmpty()) {
			addWrapped(lines, font, Text.translatable(KEY_PREFIX + "signals.none"), COLOR_TEXT, innerWidth);
			return new Block(List.copyOf(lines), blockHeight(lines.size(), font));
		}
		for (SignalEntry entry : signals) {
			long origin = first != 0L ? first : entry.nanoTime();
			SignalKind kind = entry.kind();
			String kindName = kind != null ? kind.name().toLowerCase(Locale.ROOT) : "other";
			MutableText line = Text.literal("+" + formatNanos(entry.nanoTime() - origin) + " ms  ")
					.append(Text.translatable(KEY_PREFIX + "signal." + kindName));
			String detail = entry.detail();
			if (detail != null && !detail.isEmpty()) {
				line.append("  ").append(Text.literal(detail));
			}
			int color = COLOR_TEXT;
			if (frozen && entry.nanoTime() >= frozenAt) {
				line.append(Text.translatable(KEY_PREFIX + "signal.late"));
				color = COLOR_LATE;
			}
			addWrapped(lines, font, line, color, innerWidth);
		}
		return new Block(List.copyOf(lines), blockHeight(lines.size(), font));
	}

	private static Block buildTimingsBlock(TextRenderer font, DisconnectTrace trace, int innerWidth) {
		List<Line> lines = new ArrayList<>();
		addWrapped(lines, font, Text.translatable(KEY_PREFIX + "header.timings"), COLOR_HEADER, innerWidth);
		Map<StageKey, Long> stages = trace.stagesSnapshot();
		long first = trace.firstEventNanos();
		if (first == 0L && stages.isEmpty()) {
			addWrapped(lines, font, Text.translatable(KEY_PREFIX + "timing.noStages"), COLOR_TEXT, innerWidth);
			return new Block(List.copyOf(lines), blockHeight(lines.size(), font));
		}
		long previous = first;
		for (StageKey key : StageKey.values()) {
			Long time = stages.get(key);
			if (time == null) {
				continue;
			}
			Text line = Text.translatable(KEY_PREFIX + "timing.step",
					Text.translatable(KEY_PREFIX + "stage." + key.name().toLowerCase(Locale.ROOT)),
					formatNanos(time - first), formatNanos(time - previous));
			addWrapped(lines, font, line, COLOR_TIMING, innerWidth);
			previous = time;
		}
		long frozenAt = trace.frozenAtNanos();
		if (trace.isTimingsFrozen() && frozenAt != 0L) {
			addWrapped(lines, font, Text.translatable(KEY_PREFIX + "timing.total", formatNanos(frozenAt - first)),
					COLOR_TIMING, innerWidth);
		} else {
			addWrapped(lines, font, Text.translatable(KEY_PREFIX + "timing.pending"), COLOR_TIMING, innerWidth);
		}
		return new Block(List.copyOf(lines), blockHeight(lines.size(), font));
	}

	private static void addWrapped(List<Line> lines, TextRenderer font, Text text, int color, int innerWidth) {
		List<OrderedText> wrapped = font.wrapLines(text, innerWidth);
		if (wrapped.isEmpty()) {
			lines.add(new Line(Text.empty().asOrderedText(), color));
			return;
		}
		for (OrderedText ordered : wrapped) {
			lines.add(new Line(ordered, color));
		}
	}

	private static int blockHeight(int lineCount, TextRenderer font) {
		return 2 * PADDING + Math.max(1, lineCount) * (font.fontHeight + LINE_SPACING);
	}

	private static void drawBlock(DrawContext context, TextRenderer font, int x, int blockY, int width, int clipTop,
			int clipBottom, Block block, int scrollOffset) {
		int lineHeight = font.fontHeight + LINE_SPACING;
		int panelTop = blockY - scrollOffset;
		int fillTop = Math.max(clipTop, panelTop);
		int fillBottom = Math.min(clipBottom, panelTop + block.height());
		if (fillBottom > fillTop) {
			context.fill(x, fillTop, x + width, fillBottom, COLOR_PANEL);
		}
		int lineY = panelTop + PADDING;
		for (Line line : block.lines()) {
			if (lineY + font.fontHeight > clipTop && lineY < clipBottom) {
				context.drawText(font, line.text(), x + PADDING, lineY, line.color(), true);
			}
			lineY += lineHeight;
		}
	}

	private static String formatNanos(long deltaNanos) {
		return String.format(Locale.ROOT, "%.3f", deltaNanos / 1_000_000.0);
	}
}
