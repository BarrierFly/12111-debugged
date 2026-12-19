package people.fly.client.viafabricaoutodebug;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.client.chat.PendingChatQueue;
import people.fly.config.DebuggedConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * Captures ViaFabric's client-side auto-mode version decision and reports it when the server
 * rejects the connection with a version mismatch.
 *
 * <p>ViaFabric's {@code AbstractFabricVersionProvider.getClosestServerProtocol(UserConnection)}
 * decides which protocol version to use for the connection. In auto mode
 * ({@code client-side-version = -2}, or an {@code AddressParser} address override of -2) it queries
 * {@code ProtocolAutoDetector.detectVersion(address).getNow(null)}, checks the address against the
 * {@code client-side-force-disable} list and asks {@code ProtocolUtils.isSupported(...)} whether
 * ViaVersion can translate the candidate version, falling back to the client's own protocol when the
 * address is blocked or the candidate is unsupported.</p>
 *
 * <p>This class collects all inputs of that decision through thread-local context while the provider
 * method runs (the hooks live in the ViaFabric mixins) and stores the most recent finalized auto-mode
 * decision. When a disconnect with a version-mismatch-looking reason occurs shortly after, the
 * decision is rendered on the disconnect screen, queued for the chat and written to the log.</p>
 *
 * <p>All ViaVersion/ViaFabric types are handled through reflection so this class has no compile-time
 * or runtime type dependency on them; the mixins are only applied when ViaFabric and ViaVersion are
 * installed.</p>
 */
public final class ViaFabricAutoDebug {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/viafabric");
	private static final PendingChatQueue PENDING_CHAT = new PendingChatQueue("viaFabricAutoDebug");

	private static final String ADDRESS_PARSER_CLASS = "com.viaversion.fabric.common.AddressParser";
	private static final int AUTO_VERSION = -2;

	private static final AtomicReference<AutoDecision> LATEST = new AtomicReference<>();
	private static final ThreadLocal<DecisionContext> CURRENT = new ThreadLocal<>();

	private static final String[] STRONG_MISMATCH_PHRASES = {
			"incompatible", "not compatible", "outdated",
			"version mismatch", "protocol mismatch", "wrong version", "bad version", "different version",
			"unsupported version", "unsupported client", "unsupported server", "unsupported protocol",
			"version not supported", "version is not supported", "version isn't supported",
			"client version", "server version", "protocol version",
			"update your client", "update your game", "update the client", "update minecraft",
			"不兼容", "版本不符", "版本不匹配", "版本不一致", "版本不兼容", "版本错误", "版本过低",
			"版本过旧", "版本过时", "版本不支持", "不支持该版本", "不支持此版本", "不支持这个版本",
			"旧版", "过时", "请更新", "客户端版本", "服务端版本", "服务器版本", "协议版本", "版本要求"
	};
	/**
	 * Broad words that also occur in unrelated messages ("Protocol error", "Please use /login").
	 * They only count when at least two distinct weak tokens match or a version/protocol number is present.
	 */
	private static final String[] WEAK_MISMATCH_TOKENS = {
			"version", "protocol", "mismatch", "unsupported",
			"please use", "版本", "不符", "不支持", "协议", "请使用"
	};
	private static final Pattern VERSION_NUMBER_PATTERN = Pattern.compile(
			"(?:\\b\\d+\\.\\d+(?:\\.\\d+)?\\b)|(?:(?:protocol|version|协议|版本)\\s*[:#=]?\\s*-?\\d+)");

	private ViaFabricAutoDebug() {
	}

	// ------------------------------------------------------------------ decision capture

	/** Called at HEAD of {@code AbstractFabricVersionProvider.getClosestServerProtocol}. */
	public static void onProviderHead(Object provider, Object connection) {
		// Discard a context leaked by a previous call that threw before its RETURN hook.
		CURRENT.remove();

		AutoDecision decision = new AutoDecision();
		try {
			decision.providerClass = provider != null ? provider.getClass().getName() : "?";

			if (connection != null) {
				decision.clientSide = Boolean.TRUE.equals(invokeNoArg(connection, "isClientSide"));
				Object protocolInfo = invokeNoArg(connection, "getProtocolInfo");
				if (protocolInfo != null) {
					decision.clientProtocol = describeProtocol(invokeNoArg(protocolInfo, "protocolVersion"));
				}
				Object channel = invokeNoArg(connection, "getChannel");
				if (channel != null) {
					Object remote = invokeNoArg(channel, "remoteAddress");
					if (remote instanceof SocketAddress socketAddress) {
						decision.address = socketAddress;
					}
				}
			}
			decision.remoteAddress = decision.address != null ? String.valueOf(decision.address) : "unknown";

			Object config = invokeNoArg(provider, "getConfig");
			if (config != null) {
				decision.clientSideEnabled = Boolean.TRUE.equals(invokeNoArg(config, "isClientSideEnabled"));
				Object version = invokeNoArg(config, "getClientSideVersion");
				if (version instanceof Number number) {
					decision.configClientSideVersion = number.intValue();
				}
			} else {
				decision.captureError = "ViaFabric config object unavailable";
			}

			if (decision.address instanceof InetSocketAddress inetAddress) {
				try {
					decision.hostName = inetAddress.getHostName();
				} catch (Throwable t) {
					decision.hostName = inetAddress.getHostString();
				}
				try {
					Class<?> parserClass = Class.forName(ADDRESS_PARSER_CLASS);
					Method parse = parserClass.getMethod("parse", String.class);
					Object parser = parse.invoke(null, decision.hostName);
					if (parser != null) {
						Object protocol = invokeNoArg(parser, "protocol");
						if (protocol instanceof Number number) {
							decision.addressProtocol = number.intValue();
						}
						Object serverAddress = invokeNoArg(parser, "serverAddress");
						if (serverAddress instanceof String text) {
							decision.parsedServerAddress = text;
						}
					}
				} catch (Throwable t) {
					decision.addressParseError = String.valueOf(t);
				}
			}

			if (decision.addressProtocol != null) {
				decision.requestedVersion = decision.addressProtocol;
				decision.requestedSource = RequestedSource.ADDRESS;
			} else {
				decision.requestedVersion = decision.configClientSideVersion;
				decision.requestedSource = RequestedSource.CONFIG;
			}

			decision.autoMode = decision.clientSide && decision.clientSideEnabled
					&& decision.requestedVersion == AUTO_VERSION;
		} catch (Throwable t) {
			decision.captureError = "capture failed: " + t;
			LOGGER.debug("Failed to inspect ViaFabric version provider call", t);
		}
		CURRENT.set(new DecisionContext(decision));
	}

	/** Called at RETURN of {@code AbstractFabricVersionProvider.getClosestServerProtocol}. */
	public static void onProviderReturn(Object returnValue) {
		DecisionContext context = CURRENT.get();
		CURRENT.remove();
		if (context == null) {
			return;
		}
		AutoDecision decision = context.decision;
		try {
			if (!decision.autoMode || decision.finalized) {
				return;
			}
			decision.finalVersion = describeProtocol(returnValue);
			decision.finalizedAtMs = System.currentTimeMillis();
			decision.finalized = true;
			if (decision.captureError != null) {
				LOGGER.debug("ViaFabric auto-mode decision not recorded: {}", decision.captureError);
				return;
			}
			LATEST.set(decision);
			LOGGER.debug("Recorded ViaFabric auto-mode decision for {}: candidate={}, blocked={}, supported={}, final={}",
					decision.remoteAddress, plain(decision.candidateServerVersion), decision.blocked,
					decision.supported, plain(decision.finalVersion));
		} catch (Throwable t) {
			LOGGER.debug("Failed to finalize ViaFabric auto-mode decision", t);
		}
	}

	/** Called at RETURN of {@code AbstractFabricVersionProvider.checkAddressBlocked(SocketAddress)}. */
	public static void onAddressBlocked(SocketAddress address, boolean blocked) {
		DecisionContext context = CURRENT.get();
		if (context == null) {
			return;
		}
		AutoDecision decision = context.decision;
		if (!decision.autoMode) {
			return;
		}
		decision.blocked = blocked;
		decision.blockedChecked = true;
	}

	/** Called at RETURN of {@code ProtocolUtils.isSupported(ProtocolVersion, ProtocolVersion)}. */
	public static void onIsSupported(Object serverVersion, Object clientVersion, boolean supported) {
		DecisionContext context = CURRENT.get();
		if (context == null) {
			return;
		}
		AutoDecision decision = context.decision;
		if (!decision.autoMode) {
			return;
		}
		decision.candidateServerVersion = describeProtocol(serverVersion);
		if (decision.clientProtocol == null) {
			decision.clientProtocol = describeProtocol(clientVersion);
		}
		decision.supported = supported;
		decision.supportedChecked = true;
	}

	/** Called at RETURN of {@code ProtocolAutoDetector.detectVersion(InetSocketAddress)}. */
	public static void onDetectVersionReturned(InetSocketAddress address, Object futureObject) {
		DecisionContext context = CURRENT.get();
		if (context == null) {
			return;
		}
		AutoDecision decision = context.decision;
		if (!decision.autoMode) {
			return;
		}
		decision.detectCalled = true;
		decision.detectAddress = String.valueOf(address);
		if (futureObject instanceof CompletableFuture<?> future) {
			attachFuture(decision, future);
		} else if (futureObject == null) {
			decision.detectReturnedNull = true;
		}
	}

	/**
	 * Called from the redirect around {@code CompletableFuture.getNow(Object)} inside
	 * {@code getClosestServerProtocol}, capturing the exact value (or exception) the provider saw.
	 */
	public static void onAutoDetectNow(Object futureObject, Object result, Throwable thrown) {
		DecisionContext context = CURRENT.get();
		if (context == null) {
			return;
		}
		AutoDecision decision = context.decision;
		if (!decision.autoMode) {
			return;
		}
		decision.getNowCalled = true;
		if (futureObject instanceof CompletableFuture<?> future) {
			// Fallback when the ProtocolAutoDetector hook could not be applied: still observe the final result.
			attachFuture(decision, future);
		}
		if (thrown != null) {
			decision.immediateThrowable = unwrap(thrown);
			decision.immediateResult = null;
			decision.immediateWasNull = false;
		} else if (result == null) {
			decision.immediateThrowable = null;
			decision.immediateResult = null;
			decision.immediateWasNull = true;
		} else {
			decision.immediateThrowable = null;
			decision.immediateResult = describeProtocol(result);
			decision.immediateWasNull = false;
		}
	}

	private static void attachFuture(AutoDecision decision, CompletableFuture<?> future) {
		if (future == null || !decision.detectFuture.compareAndSet(null, future)) {
			return;
		}
		decision.detectFutureSeen = true;
		decision.futureDoneAtDetectReturn = future.isDone();
		try {
			future.whenComplete((value, error) -> {
				if (error != null) {
					decision.futureFailure = unwrap(error);
				} else if (value == null) {
					decision.futureCompletedWithNull = true;
					decision.futureResult = null;
				} else {
					decision.futureResult = describeProtocol(value);
				}
				decision.futureCompleted = true;
			});
		} catch (Throwable t) {
			decision.futureFailure = t;
			decision.futureCompleted = true;
		}
	}

	// ------------------------------------------------------------------ disconnect handling

	/**
	 * Called from the {@code onDisconnected} mixins of {@code ClientLoginNetworkHandler} and
	 * {@code ClientCommonNetworkHandler}. Appends the diagnostic block to the disconnect reason when
	 * a recent auto-mode decision exists and the reason looks like a version mismatch.
	 */
	public static DisconnectionInfo handleDisconnect(DisconnectionInfo info, String phase, Object handler) {
		try {
			if (info == null) {
				return null;
			}
			DebuggedConfig root = DebuggedConfig.get();
			DebuggedConfig.ViaFabricAutoDebugConfig config = root != null ? root.viaFabricAutoDebug : null;
			if (config == null || !config.enabled) {
				return info;
			}

			Text reason = info.reason();
			String reasonString = reason != null ? reason.getString() : "";
			if (!looksLikeVersionMismatch(reasonString)) {
				return info;
			}

			AutoDecision decision = LATEST.get();
			if (decision == null || !decision.finalized || !decision.autoMode) {
				return info;
			}
			long now = System.currentTimeMillis();
			long ttlMs = Math.max(1L, config.decisionTtlSeconds) * 1000L;
			if (now - decision.finalizedAtMs > ttlMs) {
				LATEST.compareAndSet(decision, null);
				return info;
			}

			// Prefer the decision of the same remote address; fall back to the latest decision when the
			// address is unavailable on either side.
			SocketAddress remote = extractRemoteAddress(handler);
			if (remote != null && decision.address != null && !sameAddress(remote, decision.address)) {
				return info;
			}

			if (!decision.consumed.compareAndSet(false, true)) {
				return info;
			}

			if (config.logMessage) {
				LOGGER.warn("[debugging-12111] ViaFabric auto-mode version mismatch during {} disconnect (reason: {}):\n{}",
						phase, reasonString, ViaFabricAutoDebugText.buildPlain(decision));
			}
			if (config.chatMessage) {
				// The chat HUD is cleared by MinecraftClient.disconnect and no player exists during
				// login/config disconnects, so queue the message for the next in-game tick.
				PENDING_CHAT.enqueue(ViaFabricAutoDebugText.buildChat(decision));
			}
			if (config.appendToDisconnectScreen && reason != null) {
				Text diagnostic = ViaFabricAutoDebugText.buildScreen(decision);
				Text newReason = Text.empty().append(reason).append(Text.literal("\n\n")).append(diagnostic);
				return new DisconnectionInfo(newReason, info.report(), info.bugReportLink());
			}
			return info;
		} catch (Throwable t) {
			LOGGER.warn("Failed to build ViaFabric auto-mode disconnect diagnostics", t);
			return info;
		}
	}

	/** Fabric client tick: delivers queued chat diagnostics once the player is back in a world. */
	public static void flushPendingChat(net.minecraft.client.MinecraftClient client) {
		PENDING_CHAT.flush(client);
	}

	private static SocketAddress extractRemoteAddress(Object handler) {
		if (handler == null) {
			return null;
		}
		try {
			Class<?> type = handler.getClass();
			while (type != null && type != Object.class) {
				try {
					Field field = type.getDeclaredField("connection");
					if (ClientConnection.class.isAssignableFrom(field.getType())) {
						field.setAccessible(true);
						Object value = field.get(handler);
						if (value instanceof ClientConnection connection) {
							return connection.getAddress();
						}
						return null;
					}
				} catch (NoSuchFieldException ignored) {
					// keep walking up the hierarchy (e.g. ClientPlayNetworkHandler -> ClientCommonNetworkHandler)
				}
				type = type.getSuperclass();
			}
		} catch (Throwable t) {
			// Address matching is best-effort only.
		}
		return null;
	}

	/**
	 * Lenient comparison of the remote address recorded from ViaVersion's channel with the address
	 * of the Minecraft connection that is disconnecting. The two normally come from the same Netty
	 * channel, so the string form is identical; host/port comparison covers resolved/unresolved forms.
	 */
	private static boolean sameAddress(SocketAddress first, SocketAddress second) {
		if (first == null || second == null) {
			return true;
		}
		if (String.valueOf(first).equals(String.valueOf(second))) {
			return true;
		}
		if (first instanceof InetSocketAddress a && second instanceof InetSocketAddress b) {
			if (a.getPort() != b.getPort()) {
				return false;
			}
			if (a.getHostString().equalsIgnoreCase(b.getHostString())) {
				return true;
			}
			return a.getAddress() != null && b.getAddress() != null
					&& java.util.Arrays.equals(a.getAddress().getAddress(), b.getAddress().getAddress());
		}
		return false;
	}

	/** {@return whether a disconnect reason text looks like a client/server version mismatch} */
	public static boolean looksLikeVersionMismatch(String reason) {
		if (reason == null) {
			return false;
		}
		String text = reason.toLowerCase(Locale.ROOT).trim();
		if (text.isEmpty()) {
			return false;
		}
		for (String phrase : STRONG_MISMATCH_PHRASES) {
			if (text.contains(phrase)) {
				return true;
			}
		}
		int weakHits = 0;
		for (String token : WEAK_MISMATCH_TOKENS) {
			if (text.contains(token)) {
				weakHits++;
			}
		}
		if (weakHits == 0) {
			return false;
		}
		if (weakHits >= 2) {
			return true;
		}
		return VERSION_NUMBER_PATTERN.matcher(text).find();
	}

	// ------------------------------------------------------------------ reflection helpers

	static VersionInfo describeProtocol(Object protocolVersion) {
		if (protocolVersion == null) {
			return null;
		}
		try {
			Object version = invokeNoArg(protocolVersion, "getVersion");
			Object name = invokeNoArg(protocolVersion, "getName");
			Object known = invokeNoArg(protocolVersion, "isKnown");
			int protocol = version instanceof Number number ? number.intValue() : Integer.MIN_VALUE;
			String versionName = name instanceof String text ? text : String.valueOf(name);
			boolean isKnown = known instanceof Boolean bool && bool;
			return new VersionInfo(versionName, protocol, isKnown);
		} catch (Throwable t) {
			return new VersionInfo(String.valueOf(protocolVersion), Integer.MIN_VALUE, false);
		}
	}

	private static Object invokeNoArg(Object target, String methodName) throws Exception {
		if (target == null) {
			return null;
		}
		Method method = findNoArgMethod(target.getClass(), methodName);
		method.setAccessible(true);
		return method.invoke(target);
	}

	/**
	 * Finds a no-argument method on the class or its superclasses. Declared (non-public) methods such
	 * as {@code AbstractFabricVersionProvider.getConfig()} are found as well; public interface methods
	 * are used as a fallback.
	 */
	private static Method findNoArgMethod(Class<?> type, String methodName) throws NoSuchMethodException {
		Class<?> current = type;
		while (current != null && current != Object.class) {
			try {
				return current.getDeclaredMethod(methodName);
			} catch (NoSuchMethodException ignored) {
				current = current.getSuperclass();
			}
		}
		return type.getMethod(methodName);
	}

	private static Throwable unwrap(Throwable throwable) {
		Throwable current = throwable;
		for (int i = 0; i < 8 && current != null; i++) {
			if ((current instanceof CompletionException || current instanceof ExecutionException)
					&& current.getCause() != null) {
				current = current.getCause();
			} else {
				break;
			}
		}
		return current != null ? current : throwable;
	}

	static String throwableText(Throwable throwable) {
		if (throwable == null) {
			return "?";
		}
		Throwable root = unwrap(throwable);
		String message = root.getMessage();
		String type = root.getClass().getSimpleName();
		return message != null && !message.isEmpty() ? type + ": " + message : type;
	}

	static String plain(VersionInfo info) {
		if (info == null) {
			return "(none)";
		}
		String protocol = info.protocol == Integer.MIN_VALUE ? "?" : Integer.toString(info.protocol);
		return info.name + " (protocol " + protocol + (info.known ? "" : ", unknown") + ")";
	}

	// ------------------------------------------------------------------ data types

	enum RequestedSource {
		CONFIG, ADDRESS
	}

	record VersionInfo(String name, int protocol, boolean known) {
	}

	private static final class DecisionContext {
		final AutoDecision decision;

		DecisionContext(AutoDecision decision) {
			this.decision = decision;
		}
	}

	static final class AutoDecision {
		String providerClass = "?";
		String remoteAddress = "unknown";
		String hostName = "";
		String parsedServerAddress = "";
		String detectAddress = "";
		SocketAddress address;
		boolean clientSide;
		boolean clientSideEnabled;
		int configClientSideVersion = -1;
		Integer addressProtocol;
		int requestedVersion = -1;
		RequestedSource requestedSource = RequestedSource.CONFIG;
		VersionInfo clientProtocol;
		boolean autoMode;
		String captureError;
		String addressParseError;

		// Auto-detection
		volatile boolean detectCalled;
		volatile boolean detectReturnedNull;
		volatile boolean detectFutureSeen;
		volatile boolean futureDoneAtDetectReturn;
		final AtomicReference<CompletableFuture<?>> detectFuture = new AtomicReference<>();
		volatile boolean futureCompleted;
		volatile VersionInfo futureResult;
		volatile boolean futureCompletedWithNull;
		volatile Throwable futureFailure;
		volatile boolean getNowCalled;
		volatile VersionInfo immediateResult;
		volatile boolean immediateWasNull;
		volatile Throwable immediateThrowable;

		// Fallback checks
		volatile boolean blockedChecked;
		volatile boolean blocked;
		volatile boolean supportedChecked;
		volatile boolean supported;
		volatile VersionInfo candidateServerVersion;

		// Final result
		volatile VersionInfo finalVersion;
		volatile boolean finalized;
		volatile long finalizedAtMs;
		final AtomicBoolean consumed = new AtomicBoolean();
	}
}
