package people.fly.client.disconnectdebug;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DisconnectDetailsWidget extends ClickableWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");
	private static final double SCROLL_STEP = 18.0;

	private final Object screen;
	private int scrollOffset;
	private int lastMaxScroll;
	private int lastSignalCount = -1;
	private boolean followBottom = true;

	public DisconnectDetailsWidget(Object screen, int x, int y, int width, int height) {
		super(x, y, width, height, Text.empty());
		this.screen = screen;
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		try {
			if (screen == null || !DisconnectDebug.isEnabled() || context == null) {
				return;
			}
			DisconnectTrace trace = DisconnectDebug.traceForScreen(screen);
			if (trace == null) {
				return;
			}
			DisconnectDebug.onScreenFirstRender(screen);
			TextRenderer font = MinecraftClient.getInstance().textRenderer;
			if (font == null) {
				return;
			}
			boolean timingsFrozen = trace.isTimingsFrozen();
			int signalCount = trace.signalsSnapshot().size();
			boolean signalsChanged = signalCount != lastSignalCount;
			int drawnOffset = clampScroll(followBottom && signalsChanged ? lastMaxScroll : scrollOffset);
			DisconnectDetailsRenderer.Layout layout = DisconnectDetailsRenderer.render(context, font, trace,
					getX(), getY(), getWidth(), getHeight(), drawnOffset, timingsFrozen);
			lastMaxScroll = layout.maxScroll();
			scrollOffset = clampScroll(followBottom && signalsChanged ? lastMaxScroll : drawnOffset);
			if (scrollOffset != drawnOffset) {
				DisconnectDetailsRenderer.render(context, font, trace, getX(), getY(), getWidth(), getHeight(),
						scrollOffset, timingsFrozen);
			}
			lastSignalCount = signalCount;
		} catch (Throwable t) {
			LOGGER.debug("Failed to render disconnect details", t);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (mouseX < (double) getX() || mouseX >= (double) (getX() + getWidth())
				|| mouseY < (double) getY() || mouseY >= (double) (getY() + getHeight())) {
			return false;
		}
		if (verticalAmount != 0.0) {
			scrollOffset = clampScroll((int) Math.round((double) scrollOffset - verticalAmount * SCROLL_STEP));
			followBottom = scrollOffset >= lastMaxScroll;
		}
		return true;
	}

	@Override
	public void setDimensions(int width, int height) {
		super.setDimensions(width, height);
		scrollOffset = clampScroll(scrollOffset);
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
	}

	private int clampScroll(int value) {
		return Math.max(0, Math.min(lastMaxScroll, value));
	}
}
