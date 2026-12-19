package dev.processdetails.worldsave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.processdetails.ProcessDetails;
import people.fly.config.DebuggedConfig;

/**
 * Point-in-time view of the JVM's live daemon threads, shown on the save
 * screen so it is visible what background work outlives the integrated
 * server while it shuts down.
 *
 * <p>The JDK exposes no thread start time, so a thread's uptime is measured
 * from the first snapshot that saw it. Sampling starts at mod initialization
 * and continues on the client tick and on the save screen's own render call,
 * which keeps that measurement close to the real spawn time for threads
 * created after the mod loads; threads that were already running then show a
 * shorter uptime than they really have.</p>
 *
 * <p>Uptime is computed against {@link System#nanoTime()} at read time rather
 * than baked into the snapshot, because the save screen is drawn from
 * {@code MinecraftClient#runTick(false)} while the integrated server shuts down:
 * {@code MinecraftClient#tick()} does not run there, and {@code Util#getMeasuringTimeMs()} is
 * backed by GLFW's timer on the client, which does not keep up inside that
 * blocking wait loop. A monotonic clock plus read-time arithmetic makes the
 * displayed age advance every frame regardless of sampling cadence.</p>
 *
 * <p>Sampled and read on the main thread only; the snapshot is swapped
 * atomically so a reader never sees a half-built list.</p>
 */
public final class DaemonThreads {
	private static final long SAMPLE_INTERVAL_NANOS = 500_000_000L;
	private static final Map<Long, Long> firstSeenNanos = new HashMap<>();
	private static volatile Snapshot snapshot = Snapshot.EMPTY;
	private static volatile long lastSampleNanos;
	private static volatile boolean sampled;

	private DaemonThreads() {
	}

	/** Refreshes the snapshot if the sample interval has elapsed; otherwise a no-op. */
	public static void sample() {
		DebuggedConfig.ProcessDetailsConfig config = DebuggedConfig.get().processDetails;
		if (!config.enabled || !config.worldSaveDetails) {
			return;
		}
		long now = System.nanoTime();
		if (sampled && now - lastSampleNanos < SAMPLE_INTERVAL_NANOS) {
			return;
		}
		sampled = true;
		lastSampleNanos = now;

		List<Thread> daemons = enumerateDaemons();
		Set<Long> alive = new HashSet<>();
		List<Entry> entries = new ArrayList<>(daemons.size());
		for (Thread thread : daemons) {
			long id = thread.threadId();
			alive.add(id);
			Long firstSeen = firstSeenNanos.get(id);
			if (firstSeen == null) {
				firstSeen = now;
				firstSeenNanos.put(id, firstSeen);
				logNewDaemon(thread);
			}
			entries.add(new Entry(thread.getName(), thread.getState(), firstSeen));
		}
		// drop terminated threads so a recycled thread id starts a fresh uptime
		firstSeenNanos.keySet().retainAll(alive);
		// enumerate order is arbitrary; sort so consecutive snapshots diff cleanly
		entries.sort(Comparator.comparing(Entry::name));
		snapshot = new Snapshot(now, List.copyOf(entries));
	}

	/**
	 * Logs everything cheaply observable about a daemon thread the first time it
	 * is seen, so a stuck or runaway thread can be traced back after the fact.
	 */
	private static void logNewDaemon(Thread thread) {
		ThreadGroup group = thread.getThreadGroup();
		String groupName = group != null ? group.getName() : "<none>";
		ClassLoader loader = thread.getContextClassLoader();
		String loaderName = loader != null ? loader.getClass().getName() : "<none>";
		Thread current = Thread.currentThread();
		String message = String.format(Locale.ROOT,
				"New daemon thread: name='%s' id=%d state=%s daemon=%s priority=%d virtual=%s"
						+ " threadGroup='%s' contextClassLoader='%s'"
						+ " [sampled on '%s' id=%d]",
				thread.getName(),
				thread.threadId(),
				thread.getState(),
				thread.isDaemon(),
				thread.getPriority(),
				thread.isVirtual(),
				groupName,
				loaderName,
				current.getName(),
				current.threadId());
		ProcessDetails.LOGGER.info(message);

		StackTraceElement[] stack = thread.getStackTrace();
		if (stack.length == 0) {
			ProcessDetails.LOGGER.info("  stack: <unavailable>");
			return;
		}
		StringBuilder builder = new StringBuilder("  stack (").append(stack.length).append(" frame(s)):");
		for (StackTraceElement frame : stack) {
			builder.append("\n    at ").append(frame);
		}
		ProcessDetails.LOGGER.info(builder.toString());
	}

	/** Latest snapshot, refreshed first when the last sample is older than the interval. */
	public static Snapshot current() {
		long now = System.nanoTime();
		if (!sampled || now - lastSampleNanos >= SAMPLE_INTERVAL_NANOS) {
			sample();
		}
		return snapshot;
	}

	/** How long the thread has been alive as of now, measured from when it was first seen. */
	public static long uptimeMillis(Entry entry) {
		return Math.max(0L, (System.nanoTime() - entry.firstSeenNanos()) / 1_000_000L);
	}

	private static List<Thread> enumerateDaemons() {
		ThreadGroup group = Thread.currentThread().getThreadGroup();
		while (group.getParent() != null) {
			group = group.getParent();
		}
		List<Thread> daemons = new ArrayList<>();
		int count;
		Thread[] buffer;
		do {
			buffer = new Thread[group.activeCount() + 16];
			count = group.enumerate(buffer, true);
		} while (count == buffer.length);
		for (int i = 0; i < count; i++) {
			if (buffer[i].isDaemon()) {
				daemons.add(buffer[i]);
			}
		}
		return daemons;
	}

	public record Snapshot(long capturedNanos, List<Entry> daemons) {
		static final Snapshot EMPTY = new Snapshot(0L, List.of());
	}

	public record Entry(String name, Thread.State state, long firstSeenNanos) {
	}
}
