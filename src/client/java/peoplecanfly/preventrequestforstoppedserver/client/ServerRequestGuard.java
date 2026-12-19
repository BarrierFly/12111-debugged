package peoplecanfly.preventrequestforstoppedserver.client;

import java.lang.ref.WeakReference;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTask;
import net.minecraft.text.Text;
import net.minecraft.util.thread.ThreadExecutor;

import peoplecanfly.preventrequestforstoppedserver.PreventRequestForStoppedServer;
import people.fly.config.DebuggedConfig;

public final class ServerRequestGuard {
	private static final SystemToast.Type TOAST_TYPE = new SystemToast.Type(15_000L);
	private static final Object LOCK = new Object();
	private static final AtomicInteger BLOCKED_REQUESTS = new AtomicInteger();
	private static final AtomicBoolean TOAST_SHOWN = new AtomicBoolean();
	private static final Set<String> LOGGED_CALL_SITES = ConcurrentHashMap.newKeySet();
	private static volatile WeakReference<MinecraftServer> stoppingServer = new WeakReference<>(null);

	private ServerRequestGuard() {
	}

	public static void onStopRequested(MinecraftServer server) {
		if (!DebuggedConfig.get().preventRequestForStoppedServer.enabled) {
			return;
		}
		boolean first;
		synchronized (LOCK) {
			first = stoppingServer.get() != server;
			if (first) {
				stoppingServer = new WeakReference<>(server);
				BLOCKED_REQUESTS.set(0);
				TOAST_SHOWN.set(false);
				LOGGED_CALL_SITES.clear();
			}
		}

		if (first) {
			PreventRequestForStoppedServer.LOGGER.info(
				"Integrated server {} is stopping; requests from other threads will be rejected",
				describeServer(server)
			);
		}
	}

	public static void onShutdownFinished(MinecraftServer server) {
		if (!DebuggedConfig.get().preventRequestForStoppedServer.enabled) {
			return;
		}
		int blocked = BLOCKED_REQUESTS.get();
		if (blocked > 0) {
			PreventRequestForStoppedServer.LOGGER.info(
				"Integrated server {} finished shutting down; {} request(s) were blocked",
				describeServer(server),
				blocked
			);
		}
	}

	public static boolean blockTask(ThreadExecutor<?> executor, String api, Object task) {
		if (!DebuggedConfig.get().preventRequestForStoppedServer.enabled) {
			return false;
		}
		if (!(executor instanceof MinecraftServer server)) {
			return false;
		}

		// Shutdown itself still needs to schedule work on the server thread.
		if (server.isOnThread() || !isUnavailable(server)) {
			return false;
		}

		report(server, api, task, null, true);
		return true;
	}

	public static boolean blockStop(MinecraftServer server, boolean waitForShutdown) {
		if (!DebuggedConfig.get().preventRequestForStoppedServer.enabled) {
			return false;
		}
		if (server.isOnThread() || !isUnavailable(server)) {
			return false;
		}

		report(server, "stop(" + waitForShutdown + ")", null, null, true);
		return true;
	}

	public static boolean blockClosedBatcher(PacketListener listener, Packet<?> packet) {
		if (!DebuggedConfig.get().preventRequestForStoppedServer.enabled) {
			return false;
		}
		report(stoppingServer.get(), "PacketApplyBatcher.add()", listener, packet, false);
		return true;
	}

	private static boolean isUnavailable(MinecraftServer server) {
		Thread serverThread = server.getThread();
		// isStopping() is also true for a just-created server whose thread is still NEW.
		boolean threadTerminated = serverThread != null && serverThread.getState() == Thread.State.TERMINATED;

		return server.isStopped()
			|| !server.isRunning()
			|| threadTerminated
			|| stoppingServer.get() == server;
	}

	private static void report(MinecraftServer server, String api, Object request, Packet<?> packet, boolean showToast) {
		int total = BLOCKED_REQUESTS.incrementAndGet();
		Thread caller = Thread.currentThread();
		StackTraceElement[] callStack = new Throwable().getStackTrace();
		String callSite = findCallSite(callStack, false);
		String signature = caller.getName() + '\n' + api + '\n' + callSite;

		if (LOGGED_CALL_SITES.add(signature)) {
			PreventRequestForStoppedServer.LOGGER.warn(
				buildReport(server, api, request, packet, caller, callStack, total)
			);
		} else {
			PreventRequestForStoppedServer.LOGGER.debug(
				"Blocked another {} from thread '{}' ({} total)",
				api,
				caller.getName(),
				total
			);
		}

		if (showToast && TOAST_SHOWN.compareAndSet(false, true)) {
			showToast(caller, api);
		}
	}

	private static String buildReport(
		MinecraftServer server,
		String api,
		Object request,
		Packet<?> packet,
		Thread caller,
		StackTraceElement[] callStack,
		int total
	) {
		StringBuilder report = new StringBuilder(4096);
		report.append('\n');
		report.append("==================== Prevent Request for Stopped Server ====================\n");
		report.append("A call into the integrated server was blocked because the server is no longer available.\n");
		report.append("Request      : ").append(api).append('\n');
		report.append("Request data : ").append(describeRequest(request)).append('\n');

		if (packet != null) {
			report.append("Packet       : ").append(describePacket(packet)).append('\n');
		}

		report.append("Blocked count: ").append(total).append('\n');
		report.append("Caller thread: ").append(describeThread(caller)).append('\n');
		report.append("Call site    : ").append(findCallSite(callStack, false)).append('\n');
		report.append("Likely mod   : ").append(findLikelyMod(callStack)).append('\n');

		if (server != null) {
			Thread serverThread = server.getThread();
			report.append("Server state : stopping=")
				.append(server.isStopping())
				.append(", stopped=")
				.append(server.isStopped())
				.append(", running=")
				.append(server.isRunning())
				.append(", trackedStop=")
				.append(stoppingServer.get() == server)
				.append(", threadState=")
				.append(serverThread == null ? "null" : serverThread.getState())
				.append('\n');
			report.append("Server       : ").append(describeServer(server)).append('\n');
			report.append("Server thread: ").append(describeThread(serverThread)).append('\n');
		} else {
			report.append("Server       : <not tracked; packet batcher is closed>\n");
		}

		report.append("Caller stack:\n").append(formatStack(callStack));

		if (server != null) {
			report.append("Server thread stack:\n").append(formatStack(server.getThread().getStackTrace()));
		}

		report.append("============================================================================");
		return report.toString();
	}

	private static String describeServer(MinecraftServer server) {
		StringBuilder description = new StringBuilder();
		description.append(server.getClass().getSimpleName()).append('@').append(Integer.toHexString(System.identityHashCode(server)));

		try {
			String levelName = server.getSaveProperties().getLevelName();
			if (levelName != null && !levelName.isEmpty()) {
				description.append(" level=\"").append(levelName).append('"');
			}
		} catch (Throwable ignored) {
		}

		try {
			description.append(" worlds=").append(server.getWorldRegistryKeys());
		} catch (Throwable ignored) {
		}

		try {
			description.append(" players=").append(server.getCurrentPlayerCount());
		} catch (Throwable ignored) {
		}

		description.append(" dedicated=").append(server.isDedicated());
		return description.toString();
	}

	private static String describeRequest(Object request) {
		if (request == null) {
			return "<none>";
		}

		Class<?> type = request.getClass();
		String className = type.getName();
		String description;

		try {
			description = String.valueOf(request);
		} catch (Throwable throwable) {
			description = "<toString failed: " + throwable.getClass().getName() + ">";
		}

		if (description == null || description.startsWith(className + '@')) {
			description = className;
		}

		if (request instanceof ServerTask serverTask) {
			description = className + " (creation ticks=" + serverTask.getCreationTicks() + ")";
		}

		if (description.length() > 300) {
			description = description.substring(0, 300) + "...";
		}

		return description;
	}

	private static String describePacket(Packet<?> packet) {
		String type;

		try {
			type = String.valueOf(packet.getPacketType());
		} catch (Throwable throwable) {
			type = packet.getClass().getName();
		}

		return type + " (" + packet.getClass().getName() + ")";
	}

	private static String describeThread(Thread thread) {
		if (thread == null) {
			return "<none>";
		}

		return "'" + thread.getName() + "'"
			+ " (id=" + thread.threadId()
			+ ", state=" + thread.getState()
			+ ", daemon=" + thread.isDaemon()
			+ ", priority=" + thread.getPriority()
			+ ")";
	}

	private static String findCallSite(StackTraceElement[] stack, boolean outsideMinecraft) {
		for (StackTraceElement element : stack) {
			String className = element.getClassName();
			String methodName = element.getMethodName();

			if (className.startsWith("java.")
				|| className.startsWith("jdk.")
				|| className.startsWith("sun.")
				|| className.startsWith("com.sun.")
				|| className.startsWith("org.spongepowered.")
				|| className.startsWith("org.lwjgl.")
				|| className.startsWith("net.fabricmc.")
				|| className.startsWith("net.minecraft.util.thread.")
				|| className.startsWith("peoplecanfly.preventrequestforstoppedserver.")
				|| methodName.startsWith("prss$")
				|| methodName.contains("prevent-request-for-stopped-server$")) {
				continue;
			}

			if (isEventLoopMethod(methodName)) {
				continue;
			}

			if (outsideMinecraft && className.startsWith("net.minecraft.")) {
				continue;
			}

			return element.toString();
		}

		return "<unknown>";
	}

	private static boolean isEventLoopMethod(String methodName) {
		return methodName.equals("execute")
			|| methodName.equals("executeSync")
			|| methodName.equals("send")
			|| methodName.equals("submit")
			|| methodName.equals("submitAndJoin");
	}

	private static String findLikelyMod(StackTraceElement[] stack) {
		for (StackTraceElement element : stack) {
			String modId = extractMixinModId(element.getMethodName());
			if (modId != null && !modId.equals(PreventRequestForStoppedServer.MOD_ID)) {
				return modId;
			}
		}

		return findCallSite(stack, true);
	}

	private static String extractMixinModId(String methodName) {
		for (String prefix : new String[] {"handler$", "wrapOperation$"}) {
			int start = methodName.indexOf(prefix);
			if (start < 0) {
				continue;
			}

			String[] parts = methodName.substring(start).split("\\$");
			if (parts.length >= 3 && !parts[2].isEmpty()) {
				return parts[2];
			}
		}

		return null;
	}

	private static String formatStack(StackTraceElement[] stack) {
		if (stack == null || stack.length == 0) {
			return "\t<none>\n";
		}

		StringBuilder result = new StringBuilder(stack.length * 80);
		int limit = Math.min(stack.length, 100);

		for (int i = 0; i < limit; i++) {
			result.append("\tat ").append(stack[i]).append('\n');
		}

		if (stack.length > limit) {
			result.append("\t... ").append(stack.length - limit).append(" more\n");
		}

		return result.toString();
	}

	private static void showToast(Thread caller, String api) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || !client.isRunning()) {
			return;
		}

		Text title = Text.translatable("prevent-request-for-stopped-server.toast.title");
		Text description = Text.translatable(
			"prevent-request-for-stopped-server.toast.description",
			caller.getName(),
			api
		);
		Runnable task = () -> {
			try {
				SystemToast.show(client.getToastManager(), TOAST_TYPE, title, description);
			} catch (Throwable throwable) {
				PreventRequestForStoppedServer.LOGGER.warn("Failed to show the blocked-request toast", throwable);
			}
		};

		try {
			if (client.isOnThread()) {
				task.run();
			} else {
				client.execute(task);
			}
		} catch (Throwable throwable) {
			PreventRequestForStoppedServer.LOGGER.debug("Failed to schedule the blocked-request toast", throwable);
		}
	}
}
