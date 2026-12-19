package dev.processdetails.reload;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ThreadPoolExecutor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.DryFoliageColormapResourceSupplier;
import net.minecraft.client.resource.FoliageColormapResourceSupplier;
import net.minecraft.client.resource.GrassColormapResourceSupplier;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceReload;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import dev.processdetails.ProcessDetails;
import dev.processdetails.TextLayout;
import dev.processdetails.mixin.SimpleReloadInstanceAccessor;

/**
 * Load-chain and stage details for the three vanilla biome color maps
 * (grass, foliage, dry foliage) behind their Fabric reloader ids.
 *
 * <p>Each colormap renders as a left-aligned line with the name and live
 * stage as a fixed head, and the rest as a scrolling detail (see
 * {@link TextLayout}): the pack chain behind the texture file
 * ({@code ResourceManager.getAllResources}, effective pack first —
 * "A ← B" means B provided it but A wins) and the live stage pipeline read
 * from {@link ColormapPhaseTracker}. While the listener is queued, the
 * detail shows the wait reason instead of the pack chain; when the whole
 * line still fits on screen, nothing scrolls.</p>
 *
 * <p>"What am I waiting for" semantics, verified against vanilla 1.21.11
 * {@code SimpleResourceReload} / {@code SinglePreparationResourceReloader}:</p>
 * <ul>
 *   <li><b>Queued</b> — the listener's {@code reload(...)} ran and submitted
 *       its prepare with {@code supplyAsync}, but no worker has started it.
 *       Vanilla enqueues every prepare up front and the pool drains its
 *       submission queue in FIFO order — an idle worker would pick the head
 *       task at once, so a sustained wait happens while every worker grinds
 *       through earlier prepare tasks. The line therefore reports how many
 *       submitted tasks are still pending, which task is currently at the
 *       front of the drain (the next one likely to free a worker), and the
 *       live worker load; all of it is per-frame snapshots (a task can start
 *       between two frames, which reads as a clear queue).</li>
 *   <li><b>Read done</b> — prepare finished; the listener leaves vanilla's
 *       {@code waitingReloaders} at that point (the set tracks unfinished
 *       prepares, not pending applies), but its apply still waits for
 *       {@code prepareStageFuture} (every reloader's prepare done) <em>and</em>
 *       the previous listener's apply chain — vanilla applies one reloader
 *       after another on the main thread.</li>
 * </ul>
 */
public final class ColormapStatus {
	public static final int MISSING_COLOR = 0xFFFF7070;
	private static final int MAX_LAYERS_SHOWN = 3;

	private static final Text WAIT_READING_ALL = Text.translatable("process-details.colormap.wait.reading_all");
	private static final Text WAIT_APPLY_TURN = Text.translatable("process-details.colormap.wait.apply_turn");

	private record Colormap(String key, Identifier location, Class<?> listener) {
	}

	/**
	 * The rendered state of one colormap: {@code stage} is the stage text that
	 * stays fixed behind the colormap name, {@code waits} are the wait reasons
	 * that scroll with the detail, and {@code queuedOnly} marks the queued
	 * state, whose detail shows the wait reasons instead of the texture path
	 * and pack chain.
	 */
	private record ColormapState(Text stage, List<Text> waits, boolean queuedOnly) {
		private ColormapState(Text stage) {
			this(stage, List.of(), false);
		}
	}

	private static final List<Colormap> COLORMAPS = List.of(
			new Colormap("grass", Identifier.ofVanilla("textures/colormap/grass.png"), GrassColormapResourceSupplier.class),
			new Colormap("foliage", Identifier.ofVanilla("textures/colormap/foliage.png"), FoliageColormapResourceSupplier.class),
			new Colormap("dry_foliage", Identifier.ofVanilla("textures/colormap/dry_foliage.png"), DryFoliageColormapResourceSupplier.class)
	);

	private ColormapStatus() {
	}

	public static void appendLines(List<TextLayout.Line> lines, ResourceReload reload, int detailColor, int missingColor) {
		Set<?> waiting = reload instanceof SimpleReloadInstanceAccessor accessor
				? accessor.processdetails$getWaitingReloaders()
				: Set.of();
		ResourceManager resourceManager = MinecraftClient.getInstance().getResourceManager();

		for (int i = 0; i < COLORMAPS.size(); i++) {
			Colormap colormap = COLORMAPS.get(i);
			int color = detailColor;
			Text head;
			Text detail;
			List<Resource> stack = resourceManager.getAllResources(colormap.location());
			if (stack.isEmpty()) {
				color = missingColor;
				head = Text.translatable("process-details.colormap.head.missing",
						Text.translatable("process-details.colormap." + colormap.key()));
				detail = Text.translatable("process-details.colormap.detail.missing", colormap.location());
			} else {
				ColormapState state = stateComponent(reload, waiting, i);
				head = Text.translatable("process-details.colormap.head",
						Text.translatable("process-details.colormap." + colormap.key()),
						state.stage());
				if (state.queuedOnly()) {
					detail = joinDetail(state.waits());
				} else {
					detail = joinDetail(state.waits()).append(Text.translatable(
							"process-details.colormap.detail",
							Text.literal(colormap.location().getPath()),
							Text.literal(chainDisplay(stack))));
				}
			}
			TextLayout.Line line = new TextLayout.Line(head, color).gapBefore(i == 0 ? 4 : 0);
			lines.add(line.scrollingDetail(detail));
		}
	}

	private static ColormapState stateComponent(ResourceReload reload, Set<?> waiting, int index) {
		if (reload == null || reload.isComplete()) {
			return new ColormapState(Text.translatable("process-details.colormap.state.ready"));
		}
		ColormapPhaseTracker.Phase phase = ColormapPhaseTracker.phase(index);
		long now = Util.getMeasuringTimeMs();
		if (phase.applyEnd() != ColormapPhaseTracker.NONE) {
			return new ColormapState(Text.translatable("process-details.colormap.phase.done", duration(phase.queuedAt(), phase.applyEnd())));
		}
		if (phase.applyStart() != ColormapPhaseTracker.NONE) {
			return new ColormapState(Text.translatable("process-details.colormap.phase.applying", duration(phase.applyStart(), now)));
		}
		if (phase.prepareEnd() != ColormapPhaseTracker.NONE) {
			// The listener left waitingReloaders when its prepare ended, but
			// its apply still sits behind the remaining reloaders and the gates.
			Text base = Text.translatable("process-details.colormap.phase.read_done", duration(phase.prepareEnd(), now));
			return new ColormapState(base, gateWaiters(waiting.isEmpty()), false);
		}
		if (phase.prepareStart() != ColormapPhaseTracker.NONE) {
			return new ColormapState(Text.translatable("process-details.colormap.phase.reading", duration(phase.prepareStart(), now)));
		}
		if (phase.queuedAt() != ColormapPhaseTracker.NONE) {
			Text base = Text.translatable("process-details.colormap.phase.queued", duration(phase.queuedAt(), now));
			return new ColormapState(base, backgroundExecutorState(waiting), true);
		}
		// reload() HEAD was missed (e.g. a wrapper dispatched only its own
		// reload); we never saw which stage the listener reached.
		return new ColormapState(Text.translatable("process-details.colormap.state.unknown"));
	}

	/**
	 * What a colormap that finished reading still waits for before apply:
	 * while any reloader is preparing, prepareStageFuture is still incomplete and
	 * no apply can run; once nobody is preparing, only the earlier reloaders'
	 * apply chain (vanilla runs applies sequentially) can delay its turn.
	 */
	private static List<Text> gateWaiters(boolean allRead) {
		return allRead ? List.of(WAIT_APPLY_TURN) : List.of(WAIT_READING_ALL, WAIT_APPLY_TURN);
	}

	/**
	 * Joins wait reasons into the scrolling detail, each prefixed with the
	 * separator so the fixed head can stay a plain stage text.
	 */
	private static MutableText joinDetail(List<Text> waits) {
		MutableText joined = Text.empty();
		for (Text wait : waits) {
			joined.append(" · ").append(wait);
		}
		return joined;
	}

	/**
	 * Live state of vanilla's shared background executor (the pool that runs
	 * every reloader's prepare step), read per frame without blocking. For
	 * ForkJoinPool — vanilla's actual pool — the pending submission count is
	 * the direct reason a queued colormap still waits; the worker load is
	 * context. All values are estimates; if the backing service cannot report
	 * them, the wait line degrades gracefully instead of failing the whole
	 * detail section.
	 */
	private static List<Text> backgroundExecutorState(Set<?> preparing) {
		try {
			ExecutorService service = Util.getMainWorkerExecutor().service();
			int busy;
			int max;
			Integer pending = null;
			if (service instanceof ForkJoinPool pool) {
				busy = pool.getActiveThreadCount();
				max = pool.getParallelism();
				pending = Math.max(0, pool.getQueuedSubmissionCount());
			} else if (service instanceof ThreadPoolExecutor pool) {
				busy = pool.getActiveCount();
				max = pool.getMaximumPoolSize();
			} else {
				return List.of(Text.translatable("process-details.colormap.workers.none"));
			}
			if (pending != null && pending > 0) {
				List<Text> waits = new ArrayList<>(2);
				waits.add(Text.translatable("process-details.colormap.workers.queue.pending", pending, busy, max));
				String front = PrepareOrderTracker.frontName(preparing);
				if (front != null && !front.isBlank()) {
					waits.add(Text.translatable("process-details.colormap.workers.front", front));
				}
				return List.copyOf(waits);
			}
			if (pending != null) {
				// Nothing left in the submission queue: our task was picked up
				// between frames and prepare starts on the next worker scan.
				return List.of(Text.translatable("process-details.colormap.workers.queue.clear", busy, max));
			}
			// Pools without a queue-depth probe: fall back to worker load.
			if (busy <= 0) {
				return List.of(Text.translatable("process-details.colormap.workers.idle"));
			}
			if (max <= 1) {
				return List.of(Text.translatable("process-details.colormap.workers.sole"));
			}
			return List.of(Text.translatable("process-details.colormap.workers.busy", busy, max));
		} catch (Throwable failure) {
			ProcessDetails.LOGGER.debug("Colormap background executor state unavailable", failure);
			return List.of(Text.translatable("process-details.colormap.workers.none"));
		}
	}

	private static String duration(long start, long end) {
		if (start == ColormapPhaseTracker.NONE || end < start) {
			return "-";
		}
		return String.format(Locale.ROOT, "%.1fs", (end - start) / 1000.0);
	}

	private static String chainDisplay(List<Resource> stack) {
		List<String> names = new ArrayList<>();
		int extra = 0;
		for (Resource resource : stack) {
			if (names.size() < MAX_LAYERS_SHOWN) {
				names.add(resource.getPackId());
			} else {
				extra++;
			}
		}
		String joined = String.join(" ← ", names);
		return extra > 0 ? joined + " +" + extra : joined;
	}
}
