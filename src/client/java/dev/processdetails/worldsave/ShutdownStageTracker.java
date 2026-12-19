package dev.processdetails.worldsave;

import people.fly.config.DebuggedConfig;

/**
 * Tracks which step the integrated server is on while it shuts down, so the
 * save screen can say what the client is currently waiting for.
 *
 * <p>{@code MinecraftClient#disconnect} blocks in
 * {@code while (!integratedServer.isStopping()) runTick(false)}, so the client
 * thread only learns that the server is gone, not what it is doing. The server
 * thread therefore records a coarse stage itself, and its current top stack
 * frame is read on demand: the frame names the exact method the shutdown is
 * sitting in, including phases with no dedicated hook (flushing pending chunk
 * work, closing the connection, releasing resources).</p>
 *
 * <p>Written on the server thread, read on the render thread; every field is
 * volatile and the stack frame is cached briefly because a thread dump is
 * cheap but not free.</p>
 */
public final class ShutdownStageTracker {
	private static final long STACK_CACHE_NANOS = 200_000_000L;
	private static final String STAGE_STOPPING = "process-details.save.wait.stopping";

	private static volatile boolean active;
	private static volatile String stageKey;
	private static volatile long stageSinceNanos;
	private static volatile Thread serverThread;
	private static volatile String cachedFrame;
	private static volatile long cachedFrameNanos;

	private ShutdownStageTracker() {
	}

	private static boolean isTrackingEnabled() {
		DebuggedConfig.ProcessDetailsConfig config = DebuggedConfig.get().processDetails;
		return config.enabled && config.worldSaveDetails;
	}

	/** Starts tracking on the server thread; called when {@code shutdown} begins. */
	public static void begin() {
		if (!isTrackingEnabled()) {
			active = false;
			stageKey = null;
			serverThread = null;
			cachedFrame = null;
			return;
		}
		active = true;
		serverThread = Thread.currentThread();
		cachedFrame = null;
		cachedFrameNanos = 0L;
		enter(STAGE_STOPPING);
	}

	/** Marks a named stage; the stage name is a lang key. */
	public static void enter(String key) {
		if (!active) {
			return;
		}
		stageKey = key;
		stageSinceNanos = System.nanoTime();
	}

	/** Called when {@code shutdown} returns but the server thread has not died yet. */
	public static void finish() {
		enter("process-details.save.wait.teardown");
	}

	public static boolean isActive() {
		return active;
	}

	/** Current stage, or {@code null} when nothing is being tracked. */
	public static Stage current() {
		String key = stageKey;
		if (!active || key == null || !isTrackingEnabled()) {
			return null;
		}
		long elapsed = (System.nanoTime() - stageSinceNanos) / 1_000_000L;
		return new Stage(key, serverFrame(), elapsed);
	}

	private static String serverFrame() {
		long now = System.nanoTime();
		Thread thread = serverThread;
		if (thread == null || !thread.isAlive()) {
			return null;
		}
		if (cachedFrame != null && now - cachedFrameNanos < STACK_CACHE_NANOS) {
			return cachedFrame;
		}
		cachedFrameNanos = now;
		cachedFrame = topFrame(thread);
		return cachedFrame;
	}

	private static String topFrame(Thread thread) {
		StackTraceElement[] stack = thread.getStackTrace();
		for (StackTraceElement frame : stack) {
			String className = frame.getClassName();
			if (className.startsWith("dev.processdetails") || className.startsWith("java.lang.Thread")
					|| className.startsWith("jdk.internal")) {
				continue;
			}
			String simpleName = className.substring(className.lastIndexOf('.') + 1);
			String location = frame.getFileName() != null
					? "(" + frame.getFileName() + ":" + frame.getLineNumber() + ")"
					: "";
			return simpleName + "." + frame.getMethodName() + location;
		}
		return null;
	}

	public record Stage(String key, String frame, long elapsedMillis) {
	}
}
