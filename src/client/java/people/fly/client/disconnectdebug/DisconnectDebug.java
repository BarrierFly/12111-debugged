package people.fly.client.disconnectdebug;

import java.io.IOException;
import java.nio.channels.ClosedChannelException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.client.network.ClientLoginNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.handler.PacketException;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.network.packet.s2c.login.LoginDisconnectS2CPacket;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.config.DebuggedConfig;
import people.fly.client.disconnectdebug.mixin.ClientConnectionAccessor;

public final class DisconnectDebug {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");
	private static final WeakHashMap<ClientConnection, DisconnectTrace> CONNECTION_TRACES = new WeakHashMap<>();
	private static final WeakHashMap<Object, DisconnectTrace> SCREEN_TRACES = new WeakHashMap<>();
	private static final Object ACTIVE_LOCK = new Object();
	private static volatile @Nullable DisconnectTrace latestActiveTrace;
	private static final ThreadLocal<DisconnectTrace> PENDING_SCREEN_TRACE = new ThreadLocal<>();
	private static final ThreadLocal<DisconnectTrace> CURRENT_FLOW_TRACE = new ThreadLocal<>();
	private static final WeakHashMap<ClientConnection, Boolean> CONNECT_ATTEMPTS = new WeakHashMap<>();
	private static volatile @Nullable DisconnectTrace lastConnectAttemptTrace;

	private DisconnectDebug() {
	}

	public static boolean isEnabled() {
		try {
			DebuggedConfig config = DebuggedConfig.get();
			return config != null && config.disconnectDebug != null && config.disconnectDebug.enabled;
		} catch (Throwable t) {
			LOGGER.debug("Failed to read disconnect debug config", t);
			return false;
		}
	}

	public static boolean isTrackableConnection(ClientConnection connection) {
		if (connection == null) {
			return false;
		}
		try {
			PacketListener listener = connection.getPacketListener();
			if (listener != null) {
				return listener instanceof ClientLoginNetworkHandler || listener instanceof ClientCommonNetworkHandler;
			}
			Object prePlay = readPrePlayStateListener(connection);
			if (prePlay != null) {
				return prePlay instanceof ClientLoginNetworkHandler || prePlay instanceof ClientCommonNetworkHandler;
			}
			return isConnectAttempt(connection);
		} catch (Throwable t) {
			LOGGER.debug("Failed to inspect connection listener", t);
			return false;
		}
	}

	public static void registerConnectAttempt(ClientConnection connection) {
		if (connection == null) {
			return;
		}
		try {
			synchronized (CONNECT_ATTEMPTS) {
				CONNECT_ATTEMPTS.put(connection, Boolean.TRUE);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to register disconnect debug connect attempt", t);
		}
	}

	private static boolean isConnectAttempt(ClientConnection connection) {
		if (connection == null) {
			return false;
		}
		try {
			synchronized (CONNECT_ATTEMPTS) {
				return CONNECT_ATTEMPTS.containsKey(connection);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to inspect disconnect debug connect attempt", t);
			return false;
		}
	}

	private static void noteConnectAttemptSignal(ClientConnection connection, DisconnectTrace trace) {
		try {
			if (trace != null && isConnectAttempt(connection) && trace.firstEventNanos() != 0L) {
				lastConnectAttemptTrace = trace;
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to note disconnect debug connect attempt signal", t);
		}
	}

	private static @Nullable Object readPrePlayStateListener(ClientConnection connection) {
		if (connection instanceof ClientConnectionAccessor accessor) {
			return accessor.debugged$getPrePlayStateListener();
		}
		return null;
	}

	public static @Nullable DisconnectTrace traceFor(ClientConnection connection) {
		if (connection == null) {
			return null;
		}
		try {
			synchronized (CONNECTION_TRACES) {
				return CONNECTION_TRACES.computeIfAbsent(connection, key -> new DisconnectTrace());
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to get disconnect trace for connection", t);
			return null;
		}
	}

	public static @Nullable DisconnectTrace traceIfTrackable(ClientConnection connection) {
		try {
			if (!isEnabled() || connection == null || !isTrackableConnection(connection)) {
				return null;
			}
			return traceFor(connection);
		} catch (Throwable t) {
			LOGGER.debug("Failed to resolve trackable disconnect trace", t);
			return null;
		}
	}

	public static void markActive(DisconnectTrace trace) {
		try {
			if (trace == null || !isEnabled() || trace.isAttachedToScreen()) {
				return;
			}
			synchronized (ACTIVE_LOCK) {
				latestActiveTrace = trace;
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to mark active disconnect trace", t);
		}
	}

	public static @Nullable DisconnectTrace activeTrace() {
		return latestActiveTrace;
	}

	public static void prepareScreenForConnection(ClientConnection connection) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || trace.isAttachedToScreen()) {
				return;
			}
			markActive(trace);
			CURRENT_FLOW_TRACE.set(trace);
			PENDING_SCREEN_TRACE.set(trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to prepare disconnect screen trace", t);
		}
	}

	public static void attachScreen(Object screen) {
		try {
			if (screen == null || !isEnabled()) {
				return;
			}
			DisconnectTrace trace = PENDING_SCREEN_TRACE.get();
			PENDING_SCREEN_TRACE.remove();
			if (trace == null) {
				DisconnectTrace candidate = lastConnectAttemptTrace;
				if (candidate != null && !candidate.isAttachedToScreen()) {
					long first = candidate.firstEventNanos();
					if (first != 0L && System.nanoTime() - first <= 30_000_000_000L) {
						lastConnectAttemptTrace = null;
						trace = candidate;
					}
				}
			}
			if (trace == null || trace.isAttachedToScreen()) {
				return;
			}
			trace.markAttachedToScreen();
			synchronized (SCREEN_TRACES) {
				SCREEN_TRACES.put(screen, trace);
			}
			synchronized (ACTIVE_LOCK) {
				latestActiveTrace = trace;
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to attach disconnect trace to screen", t);
		}
	}

	public static @Nullable DisconnectTrace traceForScreen(Object screen) {
		if (screen == null) {
			return null;
		}
		try {
			synchronized (SCREEN_TRACES) {
				return SCREEN_TRACES.get(screen);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to get disconnect trace for screen", t);
			return null;
		}
	}

	public static void onLocalDisconnectRequested(ClientConnection connection, DisconnectionInfo info) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null) {
				return;
			}
			String reason = "?";
			if (info != null) {
				reason = textToString(info.reason());
			}
			trace.markDisconnectRequested(reason);
			markActive(trace);
			noteConnectAttemptSignal(connection, trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record local disconnect request", t);
		}
	}

	public static void onRawChannelInactive(ClientConnection connection) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null) {
				return;
			}
			String detail = trace.isDisconnectRequested()
					? "channelInactive (close was already requested)"
					: "channelInactive (peer or transport closed the channel; TCP FIN/RST not distinguishable here)";
			trace.addSignal(SignalKind.CHANNEL_INACTIVE, detail);
			markActive(trace);
			noteConnectAttemptSignal(connection, trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record channelInactive signal", t);
		}
	}

	public static void onRawException(ClientConnection connection, Throwable cause) {
		try {
			if (isIgnoredControlFlowException(cause)) {
				return;
			}
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || cause == null) {
				return;
			}
			SignalKind kind = classifyException(cause);
			String detail = exceptionDetail(cause, null);
			long t = trace.addExceptionSignalOnce(cause, kind, detail);
			if (t != 0L) {
				trace.markStage(StageKey.EXCEPTION_CAUGHT, t);
				markActive(trace);
				noteConnectAttemptSignal(connection, trace);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record raw connection exception", t);
		}
	}

	public static void onPipelineException(ClientConnection connection, Throwable cause, String source) {
		try {
			if (isIgnoredControlFlowException(cause)) {
				return;
			}
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || cause == null) {
				return;
			}
			boolean packetException = isPacketException(cause);
			SignalKind kind = classifyException(cause);
			String detail = exceptionDetail(cause, source);
			if (packetException) {
				detail += " (vanilla ClientConnection may skip this packet exception)";
			}
			long t = trace.addExceptionSignalOnce(cause, kind, detail);
			if (t != 0L) {
				trace.markStage(StageKey.EXCEPTION_CAUGHT, t);
				markActive(trace);
				noteConnectAttemptSignal(connection, trace);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record pipeline exception", t);
		}
	}

	public static void onPacketHandlingException(ClientConnection connection, Throwable cause, String packetDescription) {
		try {
			if (isIgnoredControlFlowException(cause)) {
				return;
			}
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || cause == null) {
				return;
			}
			String detail = "packet " + packetDescription + ": " + exceptionDetail(cause, null);
			long t = trace.addExceptionSignalOnce(cause, classifyException(cause), detail);
			if (t != 0L) {
				trace.markStage(StageKey.EXCEPTION_CAUGHT, t);
			}
			markActive(trace);
			noteConnectAttemptSignal(connection, trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record packet handling exception", t);
		}
	}

	public static void onPacketSignal(ClientConnection connection, Object packet) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || packet == null) {
				return;
			}
			SignalKind kind;
			String detail;
			if (packet instanceof DisconnectS2CPacket disconnect) {
				kind = SignalKind.DISCONNECT_PACKET;
				detail = textToString(disconnect.reason());
			} else if (packet instanceof LoginDisconnectS2CPacket loginDisconnect) {
				kind = SignalKind.LOGIN_DISCONNECT_PACKET;
				detail = textToString(loginDisconnect.reason());
			} else if (packet instanceof ServerTransferS2CPacket) {
				kind = SignalKind.SERVER_TRANSFER;
				detail = packet.getClass().getSimpleName();
			} else {
				return;
			}
			trace.addSignal(kind, detail);
			markActive(trace);
			noteConnectAttemptSignal(connection, trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record packet signal", t);
		}
	}

	public static void onHandleDisconnectionStart(ClientConnection connection) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null) {
				return;
			}
			trace.markStage(StageKey.HANDLE_DISCONNECTION_START);
			markActive(trace);
			CURRENT_FLOW_TRACE.set(trace);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record handleDisconnection start", t);
		}
	}

	public static void onHandleDisconnectionEnd(ClientConnection connection) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null) {
				return;
			}
			trace.markStage(StageKey.HANDLE_DISCONNECTION_END);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record handleDisconnection end", t);
		}
	}

	public static void onStage(ClientConnection connection, StageKey key) {
		try {
			DisconnectTrace trace = traceIfTrackable(connection);
			if (trace == null || key == null) {
				return;
			}
			trace.markStage(key);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record stage {}", key, t);
		}
	}

	public static void onActiveStage(StageKey key) {
		try {
			DisconnectTrace trace = CURRENT_FLOW_TRACE.get();
			if (trace == null) {
				trace = latestActiveTrace;
			}
			if (trace != null && key != null) {
				trace.markStage(key);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record active stage {}", key, t);
		}
	}

	public static void onScreenShowStart(Object screen) {
		try {
			DisconnectTrace trace = traceForScreen(screen);
			if (trace != null) {
				trace.markStage(StageKey.SHOW_SCREEN_START);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record screen show start", t);
		}
	}

	public static void onScreenInitEnd(Object screen) {
		try {
			DisconnectTrace trace = traceForScreen(screen);
			if (trace != null) {
				trace.markStage(StageKey.SCREEN_INIT_END);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record screen init end", t);
		}
	}

	public static void onScreenFirstRender(Object screen) {
		try {
			DisconnectTrace trace = traceForScreen(screen);
			if (trace != null && !trace.isTimingsFrozen()) {
				trace.freezeTimings();
				logSummary(trace);
				if (CURRENT_FLOW_TRACE.get() == trace) {
					CURRENT_FLOW_TRACE.remove();
				}
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to finalize disconnect trace timing", t);
		}
	}

	private static void logSummary(DisconnectTrace trace) {
		List<SignalEntry> signals = trace.signalsSnapshot();
		Map<StageKey, Long> stages = trace.stagesSnapshot();
		long first = trace.firstEventNanos();
		if (first == 0L) {
			first = trace.frozenAtNanos();
		}
		StringBuilder sb = new StringBuilder();
		sb.append("Disconnect trace: ").append(signals.size()).append(" signal(s), ")
				.append(stages.size()).append(" stage(s)");
		for (SignalEntry entry : signals) {
			sb.append("\n  +").append(formatMillis(entry.nanoTime(), first)).append(" ms  ")
					.append(entry.kind()).append("  #").append(entry.sequence())
					.append("  ").append(entry.detail());
		}
		for (Map.Entry<StageKey, Long> stage : stages.entrySet()) {
			sb.append("\n  +").append(formatMillis(stage.getValue(), first)).append(" ms  ")
					.append(stage.getKey());
		}
		LOGGER.info(sb.toString());
	}

	private static String formatMillis(long nanos, long origin) {
		return String.format(Locale.ROOT, "%.1f", (nanos - origin) / 1_000_000.0);
	}

	private static SignalKind classifyTransport(Throwable cause) {
		if (cause == null) {
			return SignalKind.TRANSPORT_EXCEPTION;
		}
		boolean closedChannel = false;
		for (Throwable current = cause; current != null;) {
			if (current instanceof java.util.concurrent.TimeoutException
					|| current instanceof io.netty.handler.timeout.TimeoutException
					|| current.getClass().getName().contains("Timeout")) {
				return SignalKind.READ_TIMEOUT;
			}
			if (current instanceof ClosedChannelException) {
				closedChannel = true;
			}
			String message = current.getMessage();
			if (current instanceof IOException && message != null
					&& message.toLowerCase(Locale.ROOT).contains("reset")) {
				return SignalKind.TCP_RST;
			}
			Throwable next = current.getCause();
			if (next == current) {
				break;
			}
			current = next;
		}
		return closedChannel ? SignalKind.CONNECTION_CLOSED : SignalKind.TRANSPORT_EXCEPTION;
	}

	private static SignalKind classifyException(Throwable cause) {
		if (isDecoderException(cause)) {
			return SignalKind.DECODER_EXCEPTION;
		}
		if (isPacketException(cause)) {
			return SignalKind.PACKET_EXCEPTION;
		}
		return classifyTransport(cause);
	}

	private static String exceptionDetail(Throwable cause, @Nullable String source) {
		StringBuilder detail = new StringBuilder();
		Throwable current = cause;
		for (int depth = 0; current != null && depth < 8; depth++) {
			if (depth > 0) {
				detail.append("; caused by ");
			}
			detail.append(current.getClass().getName()).append(": ").append(String.valueOf(current.getMessage()));
			Throwable next = current.getCause();
			if (next == current) {
				break;
			}
			current = next;
		}
		String base = detail.toString();
		return source != null && !source.isEmpty() ? source + ": " + base : base;
	}

	private static boolean isPacketException(Throwable cause) {
		for (Throwable current = cause; current != null;) {
			if (current instanceof PacketException || current.getClass().getName().endsWith("PacketException")) {
				return true;
			}
			Throwable next = current.getCause();
			if (next == current) {
				break;
			}
			current = next;
		}
		return false;
	}

	private static boolean isIgnoredControlFlowException(Throwable cause) {
		Throwable current = cause;
		for (int depth = 0; current != null && depth < 16; depth++) {
			String name = current.getClass().getName();
			int dot = name.lastIndexOf('.');
			String simple = dot >= 0 ? name.substring(dot + 1) : name;
			if (simple.contains("Cancel") && simple.contains("Exception")) {
				return true;
			}
			Throwable next = current.getCause();
			if (next == current) {
				break;
			}
			current = next;
		}
		return false;
	}

	private static boolean isDecoderException(Throwable cause) {
		for (Throwable current = cause; current != null;) {
			if (current.getClass().getName().contains("DecoderException")) {
				return true;
			}
			Throwable next = current.getCause();
			if (next == current) {
				break;
			}
			current = next;
		}
		return false;
	}

	private static String textToString(@Nullable Text text) {
		try {
			return text != null ? text.getString() : "?";
		} catch (Throwable t) {
			return "?";
		}
	}
}
