package people.fly.client.chat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Small bounded queue for diagnostic chat messages that cannot be shown immediately.
 *
 * <p>Messages can only be added safely to {@code ChatHud} on the client thread while a world and
 * player are loaded. In particular, {@code MinecraftClient.disconnect} clears the chat HUD, and
 * login/config-phase disconnects happen before a player exists, so disconnect diagnostics are
 * queued here and flushed on the first client tick of the next world.</p>
 */
public final class PendingChatQueue {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/chat");
	private static final int MAX_PENDING = 8;

	private final String owner;
	private final Queue<Text> pending = new ConcurrentLinkedQueue<>();

	public PendingChatQueue(String owner) {
		this.owner = owner;
	}

	/** {@return whether the client is on its own thread and currently inside a world with a player} */
	public static boolean canSendNow(MinecraftClient client) {
		return client != null && client.isOnThread()
				&& client.player != null && client.world != null && client.inGameHud != null;
	}

	/** Sends the message now when possible, otherwise queues it for the next in-game client tick. */
	public void sendOrQueue(MinecraftClient client, Text message) {
		if (message == null) {
			return;
		}
		if (canSendNow(client)) {
			try {
				client.inGameHud.getChatHud().addMessage(message);
				return;
			} catch (Throwable t) {
				LOGGER.warn("[{}] Failed to add chat message immediately, queueing it", this.owner, t);
			}
		}
		this.enqueue(message);
	}

	/** Always queues the message; it is delivered by {@link #flush(MinecraftClient)} on a later tick. */
	public void enqueue(Text message) {
		if (message == null) {
			return;
		}
		while (this.pending.size() >= MAX_PENDING) {
			this.pending.poll();
		}
		this.pending.add(message);
	}

	/** Delivers all queued messages in FIFO order once the client is back in a world. */
	public void flush(MinecraftClient client) {
		if (this.pending.isEmpty() || !canSendNow(client)) {
			return;
		}
		Text message;
		while ((message = this.pending.poll()) != null) {
			try {
				client.inGameHud.getChatHud().addMessage(message);
			} catch (Throwable t) {
				LOGGER.warn("[{}] Failed to deliver a queued chat message", this.owner, t);
			}
		}
	}
}
