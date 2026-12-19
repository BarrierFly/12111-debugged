package people.fly.client.slotdebug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.client.slotdebug.mixin.HandledScreenAccessor;
import people.fly.config.DebuggedConfig;

/**
 * Tracks mouse clicks on slots of every {@link HandledScreen} and the first item-moving slot
 * operation triggered by that click.
 *
 * <p>Behaviour:</p>
 * <ul>
 *   <li>Pressing the left/right mouse button on a slot records a click event and highlights the
 *       clicked slot with a yellow border for {@code highlightDurationMs} (real time, measured
 *       with {@link System#nanoTime()}).</li>
 *   <li>Only slot actions performed from inside {@code HandledScreen.mouseClicked /
 *       mouseDragged / mouseReleased} are considered. Scroll-wheel actions, hotbar/number-key
 *       swaps, pick-block and programmatic {@code clickSlot} calls happen outside that flow and
 *       are ignored.</li>
 *   <li>Among the accepted actions ({@link SlotActionType#PICKUP}, {@link SlotActionType#QUICK_MOVE},
 *       {@link SlotActionType#QUICK_CRAFT} stage 1/2, {@link SlotActionType#PICKUP_ALL}) only the
 *       first one that actually changes the local screen handler (items really moved) is kept.
 *       That first operated slot gets a green highlight for {@code highlightDurationMs}.</li>
 *   <li>For drag-style batch operations the first slot is the first slot actually dragged over
 *       (tracked in {@code mouseDragged} order, not the release slot and not the last slot); the
 *       operation event is recorded when the drag is committed in {@code mouseReleased}.</li>
 *   <li>If the clicked slot and the first operated slot differ, a warning with both slot positions
 *       and the interval between the two events is written to the log and to the chat.</li>
 * </ul>
 */
public final class SlotClickDebug {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/slotclick");
	private static final int MAX_HIGHLIGHTS = 256;

	/** Screen currently executing mouseClicked/mouseDragged/mouseReleased (thread local). */
	private static final ThreadLocal<Deque<HandledScreen<?>>> FLOW_STACK = ThreadLocal.withInitial(ArrayDeque::new);
	/** Snapshot of a {@code ClientPlayerInteractionManager.clickSlot} call. */
	private static final ThreadLocal<@Nullable SlotSnapshot> CLICK_SLOT_SNAPSHOT = new ThreadLocal<>();
	/** Snapshot of a {@code CreativeInventoryScreen.onMouseClick} call (it bypasses clickSlot). */
	private static final ThreadLocal<@Nullable SlotSnapshot> CREATIVE_SNAPSHOT = new ThreadLocal<>();

	private static @Nullable PendingClick pending;
	private static final List<Highlight> highlights = new ArrayList<>();
	private static @Nullable ClientWorld lastWorld;

	private SlotClickDebug() {
	}

	private enum HighlightKind {
		CLICK,
		OPERATION
	}

	private static final class Highlight {
		final HandledScreen<?> screen;
		final int slotIndex;
		final Slot slot;
		final HighlightKind kind;
		final long startNanos;

		Highlight(HandledScreen<?> screen, int slotIndex, Slot slot, HighlightKind kind, long startNanos) {
			this.screen = screen;
			this.slotIndex = slotIndex;
			this.slot = slot;
			this.kind = kind;
			this.startNanos = startNanos;
		}
	}

	private static final class PendingClick {
		final HandledScreen<?> screen;
		final ScreenHandler handler;
		final Slot clickedSlot;
		final int clickedSlotIndex;
		final int clickedScreenX;
		final int clickedScreenY;
		final long clickNanos;
		@Nullable Slot firstDraggedSlot;
		int firstDraggedSlotIndex = -1;
		int fallbackQuickCraftSlotId = -1;
		boolean operationRecorded;

		PendingClick(HandledScreen<?> screen, ScreenHandler handler, Slot clickedSlot, int clickedSlotIndex,
				int clickedScreenX, int clickedScreenY, long clickNanos) {
			this.screen = screen;
			this.handler = handler;
			this.clickedSlot = clickedSlot;
			this.clickedSlotIndex = clickedSlotIndex;
			this.clickedScreenX = clickedScreenX;
			this.clickedScreenY = clickedScreenY;
			this.clickNanos = clickNanos;
		}
	}

	/**
	 * Snapshot of the local screen handler state taken before an accepted slot action. Comparing
	 * the copied stacks after the action tells whether items actually moved (a click on an empty
	 * slot with an empty cursor still sends a PICKUP packet in vanilla, but changes nothing).
	 */
	private static final class SlotSnapshot {
		final ScreenHandler handler;
		final ItemStack cursor;
		final ItemStack[] slotStacks;
		final SlotActionType actionType;
		final long operationNanos;
		final Slot operationSlot;
		final int operationSlotIndex;

		private SlotSnapshot(ScreenHandler handler, ItemStack cursor, ItemStack[] slotStacks,
				SlotActionType actionType, long operationNanos, Slot operationSlot, int operationSlotIndex) {
			this.handler = handler;
			this.cursor = cursor;
			this.slotStacks = slotStacks;
			this.actionType = actionType;
			this.operationNanos = operationNanos;
			this.operationSlot = operationSlot;
			this.operationSlotIndex = operationSlotIndex;
		}

		static SlotSnapshot capture(ScreenHandler handler, SlotActionType actionType, Slot operationSlot,
				int operationSlotIndex) {
			int size = handler.slots.size();
			ItemStack[] stacks = new ItemStack[size];
			for (int i = 0; i < size; i++) {
				stacks[i] = handler.slots.get(i).getStack().copy();
			}
			return new SlotSnapshot(handler, handler.getCursorStack().copy(), stacks, actionType,
					System.nanoTime(), operationSlot, operationSlotIndex);
		}

		boolean hasChanged(ScreenHandler current) {
			if (current != this.handler) {
				return false;
			}
			if (!ItemStack.areEqual(this.cursor, current.getCursorStack())) {
				return true;
			}
			int size = current.slots.size();
			if (size != this.slotStacks.length) {
				return true;
			}
			for (int i = 0; i < size; i++) {
				if (!ItemStack.areEqual(this.slotStacks[i], current.slots.get(i).getStack())) {
					return true;
				}
			}
			return false;
		}
	}

	// ------------------------------------------------------------------ config / helpers

	private static DebuggedConfig.@Nullable SlotClickDebugConfig enabledConfig() {
		DebuggedConfig.SlotClickDebugConfig config = DebuggedConfig.get().slotClickDebug;
		return config != null && config.enabled ? config : null;
	}

	private static HandledScreenAccessor access(HandledScreen<?> screen) {
		return (HandledScreenAccessor) (Object) screen;
	}

	private static void clearTracking() {
		pending = null;
		highlights.clear();
	}

	private static boolean isExpired(Highlight highlight, long now, long durationNanos) {
		return durationNanos <= 0L || now - highlight.startNanos >= durationNanos;
	}

	private static void addHighlight(HandledScreen<?> screen, int slotIndex, Slot slot, HighlightKind kind,
			long startNanos) {
		if (highlights.size() >= MAX_HIGHLIGHTS) {
			DebuggedConfig.SlotClickDebugConfig config = enabledConfig();
			long durationNanos = config == null ? 0L : config.highlightDurationMs * 1_000_000L;
			long now = System.nanoTime();
			highlights.removeIf(h -> h.screen != screen || isExpired(h, now, durationNanos));
			if (highlights.size() >= MAX_HIGHLIGHTS) {
				highlights.remove(0);
			}
		}
		highlights.add(new Highlight(screen, slotIndex, slot, kind, startNanos));
	}

	// ------------------------------------------------------------------ click flow (HandledScreen)

	/** Starts a mouse-event flow context (called at HEAD of mouseClicked/mouseDragged/mouseReleased). */
	public static void enterFlow(HandledScreen<?> screen) {
		FLOW_STACK.get().push(screen);
		if (enabledConfig() == null) {
			clearTracking();
		}
	}

	/** Ends the innermost mouse-event flow context. */
	public static void exitFlow() {
		Deque<HandledScreen<?>> stack = FLOW_STACK.get();
		if (!stack.isEmpty()) {
			stack.pop();
		}
		if (stack.isEmpty()) {
			FLOW_STACK.remove();
			CLICK_SLOT_SNAPSHOT.remove();
			CREATIVE_SNAPSHOT.remove();
		}
	}

	private static @Nullable HandledScreen<?> currentFlowScreen() {
		Deque<HandledScreen<?>> stack = FLOW_STACK.get();
		return stack.peek();
	}

	/** HEAD of {@code HandledScreen.mouseClicked}: a new press replaces any unfinished click session. */
	public static void onMouseClickedHead(HandledScreen<?> screen) {
		enterFlow(screen);
		pending = null;
		CLICK_SLOT_SNAPSHOT.remove();
		CREATIVE_SNAPSHOT.remove();
	}

	/**
	 * Records a click event for a left/right mouse press on a slot (called after vanilla's
	 * {@code super.mouseClicked} check, right before {@code getSlotAt} is invoked).
	 */
	public static void onSlotClicked(HandledScreen<?> screen, Click click, @Nullable Slot slot) {
		if (enabledConfig() == null) {
			return;
		}
		int button = click.button();
		if (button != 0 && button != 1) {
			return;
		}
		if (slot == null) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.currentScreen != screen) {
			return;
		}
		ScreenHandler handler = screen.getScreenHandler();
		if (handler == null) {
			return;
		}
		int index = handler.slots.indexOf(slot);
		if (index < 0) {
			return;
		}
		HandledScreenAccessor access = access(screen);
		long now = System.nanoTime();
		int screenX = access.slotClickDebug$getX() + slot.x;
		int screenY = access.slotClickDebug$getY() + slot.y;
		pending = new PendingClick(screen, handler, slot, index, screenX, screenY, now);
		addHighlight(screen, index, slot, HighlightKind.CLICK, now);
	}

	/**
	 * Called at RETURN of {@code HandledScreen.mouseDragged} when the slot under the cursor is now
	 * part of {@code cursorDragSlots}. Records the first dragged-over slot in drag order.
	 */
	public static void onDragSlot(HandledScreen<?> screen, Slot slot) {
		if (enabledConfig() == null) {
			return;
		}
		PendingClick current = pending;
		if (current == null || current.screen != screen || current.operationRecorded
				|| current.firstDraggedSlot != null) {
			return;
		}
		ScreenHandler handler = screen.getScreenHandler();
		if (handler == null || handler != current.handler) {
			return;
		}
		int index = handler.slots.indexOf(slot);
		if (index < 0) {
			return;
		}
		current.firstDraggedSlot = slot;
		current.firstDraggedSlotIndex = index;
	}

	/** RETURN of {@code HandledScreen.mouseReleased}: finishes the click flow session. */
	public static void onMouseReleasedReturn(HandledScreen<?> screen) {
		if (pending != null && pending.screen == screen) {
			pending = null;
		}
		CLICK_SLOT_SNAPSHOT.remove();
		CREATIVE_SNAPSHOT.remove();
	}

	/** HEAD of {@code HandledScreen.removed}: clears highlights/session of the removed screen. */
	public static void onScreenRemoved(HandledScreen<?> screen) {
		if (pending != null && pending.screen == screen) {
			pending = null;
		}
		highlights.removeIf(h -> h.screen == screen);
		CLICK_SLOT_SNAPSHOT.remove();
		CREATIVE_SNAPSHOT.remove();
	}

	// ------------------------------------------------------------------ slot operations (clickSlot)

	/** HEAD of {@code ClientPlayerInteractionManager.clickSlot}. */
	public static void beforeClickSlot(int syncId, int slotId, int button, SlotActionType actionType,
			PlayerEntity player) {
		CLICK_SLOT_SNAPSHOT.remove();
		if (enabledConfig() == null) {
			return;
		}
		HandledScreen<?> flowScreen = currentFlowScreen();
		if (flowScreen == null) {
			return;
		}
		PendingClick current = pending;
		if (current == null || current.screen != flowScreen || current.operationRecorded) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null || client.currentScreen != current.screen
				|| player != client.player) {
			return;
		}
		ScreenHandler handler = current.screen.getScreenHandler();
		if (handler == null || handler != current.handler || handler.syncId != syncId
				|| player.currentScreenHandler != handler) {
			return;
		}
		if (actionType == null) {
			return;
		}

		Slot operationSlot;
		int operationIndex;
		switch (actionType) {
			case PICKUP, QUICK_MOVE, PICKUP_ALL -> {
				if (slotId < 0 || slotId >= handler.slots.size()) {
					return;
				}
				operationSlot = handler.slots.get(slotId);
				operationIndex = slotId;
			}
			case QUICK_CRAFT -> {
				int stage = ScreenHandler.unpackQuickCraftStage(button);
				if (stage == 1) {
					// Stage 1 only registers dragged slots locally; remember the first one as a fallback.
					if (slotId >= 0 && slotId < handler.slots.size() && current.fallbackQuickCraftSlotId < 0) {
						current.fallbackQuickCraftSlotId = slotId;
					}
					return;
				}
				if (stage != 2) {
					// Stage 0 starts the quick craft and does not move items.
					return;
				}
				ResolvedDrag drag = resolveQuickCraftTarget(current, handler);
				if (drag == null) {
					return;
				}
				operationSlot = drag.slot;
				operationIndex = drag.index;
			}
			// SWAP (hotbar keys), CLONE (pick block) and THROW are not click-triggered pickup/place operations.
			default -> {
				return;
			}
		}
		CLICK_SLOT_SNAPSHOT.set(SlotSnapshot.capture(handler, actionType, operationSlot, operationIndex));
	}

	/** RETURN of {@code ClientPlayerInteractionManager.clickSlot}. */
	public static void afterClickSlot(PlayerEntity player) {
		SlotSnapshot snapshot = CLICK_SLOT_SNAPSHOT.get();
		CLICK_SLOT_SNAPSHOT.remove();
		if (snapshot == null) {
			return;
		}
		completeOperation(snapshot);
	}

	// ------------------------------------------------------------------ creative inventory (bypasses clickSlot)

	/**
	 * HEAD of {@code CreativeInventoryScreen.onMouseClick(Slot, int, int, SlotActionType)}. The
	 * creative inventory handles its slot clicks locally instead of calling
	 * {@code ClientPlayerInteractionManager.clickSlot}, so the same snapshot logic is applied here.
	 */
	public static void beforeCreativeSlotAction(HandledScreen<?> screen, @Nullable Slot slot, int slotId, int button,
			SlotActionType actionType) {
		CREATIVE_SNAPSHOT.remove();
		if (enabledConfig() == null) {
			return;
		}
		if (currentFlowScreen() != screen) {
			return;
		}
		PendingClick current = pending;
		if (current == null || current.screen != screen || current.operationRecorded) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.currentScreen != screen) {
			return;
		}
		ScreenHandler handler = screen.getScreenHandler();
		if (handler == null || handler != current.handler) {
			return;
		}
		if (actionType == null) {
			return;
		}

		Slot operationSlot;
		int operationIndex;
		switch (actionType) {
			case PICKUP, QUICK_MOVE, PICKUP_ALL -> {
				if (slot == null) {
					return;
				}
				operationIndex = handler.slots.indexOf(slot);
				if (operationIndex < 0) {
					return;
				}
				operationSlot = slot;
			}
			case QUICK_CRAFT -> {
				int stage = ScreenHandler.unpackQuickCraftStage(button);
				if (stage == 1) {
					if (slot != null) {
						int index = handler.slots.indexOf(slot);
						if (index >= 0 && current.fallbackQuickCraftSlotId < 0) {
							current.fallbackQuickCraftSlotId = index;
						}
					}
					return;
				}
				if (stage != 2) {
					return;
				}
				ResolvedDrag drag = resolveQuickCraftTarget(current, handler);
				if (drag == null) {
					return;
				}
				operationSlot = drag.slot;
				operationIndex = drag.index;
			}
			default -> {
				return;
			}
		}
		CREATIVE_SNAPSHOT.set(SlotSnapshot.capture(handler, actionType, operationSlot, operationIndex));
	}

	/** RETURN of {@code CreativeInventoryScreen.onMouseClick(Slot, int, int, SlotActionType)}. */
	public static void afterCreativeSlotAction(HandledScreen<?> screen) {
		SlotSnapshot snapshot = CREATIVE_SNAPSHOT.get();
		CREATIVE_SNAPSHOT.remove();
		if (snapshot == null) {
			return;
		}
		completeOperation(snapshot);
	}

	private record ResolvedDrag(Slot slot, int index) {
	}

	private static @Nullable ResolvedDrag resolveQuickCraftTarget(PendingClick current, ScreenHandler handler) {
		// Prefer the first slot actually dragged over (drag order), as long as it is still being dragged.
		if (current.firstDraggedSlot != null && current.firstDraggedSlotIndex >= 0
				&& current.firstDraggedSlotIndex < handler.slots.size()
				&& handler.slots.get(current.firstDraggedSlotIndex) == current.firstDraggedSlot
				&& access(current.screen).slotClickDebug$getCursorDragSlots().contains(current.firstDraggedSlot)) {
			return new ResolvedDrag(current.firstDraggedSlot, current.firstDraggedSlotIndex);
		}
		// Fallback: the first stage-1 slot in packet order (should only be needed if drag tracking was missed).
		if (current.fallbackQuickCraftSlotId >= 0 && current.fallbackQuickCraftSlotId < handler.slots.size()) {
			int index = current.fallbackQuickCraftSlotId;
			return new ResolvedDrag(handler.slots.get(index), index);
		}
		return null;
	}

	private static void completeOperation(SlotSnapshot snapshot) {
		if (enabledConfig() == null) {
			return;
		}
		PendingClick current = pending;
		if (current == null || current.operationRecorded) {
			return;
		}
		ScreenHandler handler = current.screen.getScreenHandler();
		if (handler == null || handler != current.handler || handler != snapshot.handler) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.currentScreen != current.screen) {
			return;
		}
		if (snapshot.operationSlotIndex < 0 || snapshot.operationSlotIndex >= handler.slots.size()
				|| handler.slots.get(snapshot.operationSlotIndex) != snapshot.operationSlot) {
			return;
		}
		if (!snapshot.hasChanged(handler)) {
			// No item actually moved (for example clicking an empty slot with an empty cursor).
			return;
		}
		recordOperation(current, snapshot.operationSlot, snapshot.operationSlotIndex, snapshot.operationNanos);
	}

	private static void recordOperation(PendingClick current, Slot operationSlot, int operationIndex, long operationNanos) {
		DebuggedConfig.SlotClickDebugConfig config = enabledConfig();
		if (config == null || current.operationRecorded) {
			return;
		}
		current.operationRecorded = true;
		addHighlight(current.screen, operationIndex, operationSlot, HighlightKind.OPERATION, operationNanos);

		boolean sameSlot = current.clickedSlotIndex == operationIndex && current.clickedSlot == operationSlot;
		if (sameSlot || !config.warnOnMismatch) {
			return;
		}

		HandledScreenAccessor access = access(current.screen);
		int operatedScreenX = access.slotClickDebug$getX() + operationSlot.x;
		int operatedScreenY = access.slotClickDebug$getY() + operationSlot.y;
		long elapsedNanos = Math.max(0L, operationNanos - current.clickNanos);
		double intervalMs = elapsedNanos / 1_000_000.0;
		String intervalText = String.format(Locale.ROOT, "%.2f", intervalMs);

		LOGGER.warn(
				"Slot click/operation mismatch: clicked slot #{} at screen ({}, {}), first operated slot #{} at screen ({}, {}), interval {} ms",
				current.clickedSlotIndex, current.clickedScreenX, current.clickedScreenY,
				operationIndex, operatedScreenX, operatedScreenY, intervalText);

		MinecraftClient client = MinecraftClient.getInstance();
		if (client != null && client.inGameHud != null) {
			Text clickedText = Text.translatable("debugging-12111.slotClickDebug.slotDescription",
					current.clickedSlotIndex, current.clickedScreenX, current.clickedScreenY);
			Text operatedText = Text.translatable("debugging-12111.slotClickDebug.slotDescription",
					operationIndex, operatedScreenX, operatedScreenY);
			Text message = Text.translatable("debugging-12111.slotClickDebug.mismatch",
					clickedText, operatedText, intervalText).formatted(Formatting.GOLD);
			client.inGameHud.getChatHud().addMessage(message);
		}
	}

	// ------------------------------------------------------------------ lifecycle / rendering

	/** Fabric client tick: clears stale sessions/highlights on screen changes and world switches. */
	public static void onClientTick(MinecraftClient client) {
		if (client == null) {
			return;
		}
		if (client.world != lastWorld) {
			lastWorld = client.world;
			clearTracking();
			return;
		}
		if (enabledConfig() == null) {
			clearTracking();
			return;
		}
		Screen currentScreen = client.currentScreen;
		if (pending != null && pending.screen != currentScreen) {
			pending = null;
		}
		if (!highlights.isEmpty()) {
			DebuggedConfig.SlotClickDebugConfig config = enabledConfig();
			long durationNanos = config == null ? 0L : config.highlightDurationMs * 1_000_000L;
			long now = System.nanoTime();
			highlights.removeIf(h -> h.screen != currentScreen || isExpired(h, now, durationNanos));
		}
	}

	/** TAIL of {@code HandledScreen.render}: draws active highlights in screen coordinates. */
	public static void render(HandledScreen<?> screen, DrawContext context) {
		DebuggedConfig.SlotClickDebugConfig config = enabledConfig();
		if (config == null) {
			clearTracking();
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.currentScreen != screen) {
			return;
		}
		ScreenHandler handler = screen.getScreenHandler();
		if (handler == null) {
			highlights.removeIf(h -> h.screen == screen);
			return;
		}

		long now = System.nanoTime();
		long durationNanos = config.highlightDurationMs * 1_000_000L;
		Iterator<Highlight> iterator = highlights.iterator();
		while (iterator.hasNext()) {
			Highlight highlight = iterator.next();
			if (highlight.screen != screen
					|| isExpired(highlight, now, durationNanos)
					|| highlight.slotIndex < 0
					|| highlight.slotIndex >= handler.slots.size()
					|| handler.slots.get(highlight.slotIndex) != highlight.slot) {
				iterator.remove();
			}
		}
		if (highlights.isEmpty()) {
			return;
		}

		HandledScreenAccessor access = access(screen);
		int baseX = access.slotClickDebug$getX();
		int baseY = access.slotClickDebug$getY();
		int yellow = config.yellowColorArgb();
		int green = config.greenColorArgb();
		// Draw yellow (click) first, then green (operation) so green stays visible when both hit the same slot.
		for (HighlightKind kind : HighlightKind.values()) {
			int color = kind == HighlightKind.CLICK ? yellow : green;
			for (Highlight highlight : highlights) {
				if (highlight.kind != kind || highlight.screen != screen) {
					continue;
				}
				Slot slot = highlight.slot;
				context.drawStrokedRectangle(baseX + slot.x, baseY + slot.y, 16, 16, color);
			}
		}
	}
}
