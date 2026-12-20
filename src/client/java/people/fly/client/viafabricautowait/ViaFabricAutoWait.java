package people.fly.client.viafabricautowait;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.client.viafabricautowait.mixin.ConnectScreenAccessor;
import people.fly.config.DebuggedConfig;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Waits for ViaFabric's client-side auto-mode server version detection when the provider asks for
 * the result before the detection future has completed.
 *
 * <p>ViaFabric calls {@code ProtocolAutoDetector.detectVersion(address).getNow(null)} in
 * {@code AbstractFabricVersionProvider.getClosestServerProtocol}. If the status query has not
 * finished yet, {@code getNow} immediately returns {@code null}, which makes ViaFabric treat the
 * server version as unknown (-2) and fall back to the client's own protocol. This feature replaces
 * that immediate {@code null} with a visible notice on the connecting screen and waits (bounded by
 * {@code viaFabricAutoWait.timeoutSeconds}) for the detection future to complete, then returns its
 * value. On timeout or interruption the original {@code null} fallback is returned so the
 * connection still proceeds; exceptional completion is propagated like {@code getNow} would.</p>
 */
public final class ViaFabricAutoWait {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/viafabric");

	private ViaFabricAutoWait() {
	}

	/**
	 * Resolves the value of the auto-detection future for ViaFabric's {@code getNow(null)} call.
	 * When the future is still pending and this feature is enabled, displays a waiting notice on the
	 * connecting screen and blocks up to the configured timeout for the future to complete.
	 *
	 * @param future        the detection future returned by {@code detectVersion}
	 * @param valueIfAbsent the fallback value ViaFabric passed to {@code getNow} ({@code null})
	 * @return the completed value, or {@code valueIfAbsent} when absent/timed out/interrupted
	 * @throws CompletionException if the future completed exceptionally (matching {@code getNow})
	 */
	public static Object resolve(CompletableFuture<?> future, Object valueIfAbsent) {
		if (future == null) {
			return valueIfAbsent;
		}
		if (future.isDone()) {
			return getNow(future, valueIfAbsent);
		}

		DebuggedConfig root = DebuggedConfig.get();
		DebuggedConfig.ViaFabricAutoWaitConfig config = root != null ? root.viaFabricAutoWait : null;
		if (config == null || !config.enabled) {
			return getNow(future, valueIfAbsent);
		}

		long timeoutSeconds = config.timeoutSeconds;
		long timeoutMs = TimeUnit.SECONDS.toMillis(timeoutSeconds);
		WaitingNotice notice = showWaitingNotice(timeoutSeconds);
		LOGGER.info("[debugging-12111] ViaFabric auto-mode server version detection is not complete yet; "
				+ "waiting up to {}s for it to finish before choosing the server version", timeoutSeconds);
		try {
			Object value = future.get(timeoutMs, TimeUnit.MILLISECONDS);
			LOGGER.info("[debugging-12111] ViaFabric auto-mode server version detection finished while waiting: {}",
					value != null ? value : "null (no version)");
			return value != null ? value : valueIfAbsent;
		} catch (TimeoutException e) {
			LOGGER.warn("[debugging-12111] Timed out after {}s waiting for ViaFabric auto-mode server version "
					+ "detection; keeping the original null fallback", timeoutSeconds);
			return valueIfAbsent;
		} catch (ExecutionException e) {
			Throwable cause = e.getCause() != null ? e.getCause() : e;
			throw new CompletionException(cause);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			LOGGER.warn("[debugging-12111] Interrupted while waiting for ViaFabric auto-mode server version "
					+ "detection; keeping the original null fallback");
			return valueIfAbsent;
		} finally {
			notice.restore();
		}
	}

	@SuppressWarnings("unchecked")
	private static Object getNow(CompletableFuture<?> future, Object valueIfAbsent) {
		return ((CompletableFuture<Object>) future).getNow(valueIfAbsent);
	}

	/**
	 * Schedules the waiting text on the current connecting screen. The text is applied on the
	 * client thread and only replaces the status of a {@code ConnectScreen}; the previous status is
	 * restored when the wait ends (unless the screen or status changed in the meantime).
	 */
	private static WaitingNotice showWaitingNotice(long timeoutSeconds) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null) {
			return WaitingNotice.NONE;
		}
		Text waitingText = Text.translatable("debugging-12111.viaFabricAutoWait.loadingScreenMessage", timeoutSeconds);
		WaitingNotice notice = new WaitingNotice(client, waitingText);
		try {
			runOnClient(client, () -> {
				Screen screen = client.currentScreen;
				if (screen instanceof ConnectScreenAccessor accessor) {
					notice.screen = screen;
					notice.previousStatus = accessor.viaFabricAutoWait$getStatus();
					accessor.viaFabricAutoWait$setStatus(waitingText);
					notice.applied = true;
				}
			});
		} catch (Throwable t) {
			LOGGER.debug("[debugging-12111] Failed to show ViaFabric auto-mode waiting notice on the connecting screen", t);
		}
		return notice;
	}

	private static void runOnClient(MinecraftClient client, Runnable task) {
		if (client.isOnThread()) {
			task.run();
		} else {
			client.execute(task);
		}
	}

	private static final class WaitingNotice {
		static final WaitingNotice NONE = new WaitingNotice(null, null);

		private final MinecraftClient client;
		private final Text waitingText;
		volatile Screen screen;
		volatile Text previousStatus;
		volatile boolean applied;

		WaitingNotice(MinecraftClient client, Text waitingText) {
			this.client = client;
			this.waitingText = waitingText;
		}

		void restore() {
			if (this.client == null || this.waitingText == null) {
				return;
			}
			try {
				runOnClient(this.client, () -> {
					if (!this.applied) {
						return;
					}
					if (this.client.currentScreen == this.screen
							&& this.screen instanceof ConnectScreenAccessor accessor
							&& accessor.viaFabricAutoWait$getStatus() == this.waitingText) {
						accessor.viaFabricAutoWait$setStatus(this.previousStatus);
					}
				});
			} catch (Throwable t) {
				LOGGER.debug("[debugging-12111] Failed to restore ViaFabric auto-mode connecting screen status", t);
			}
		}
	}
}
