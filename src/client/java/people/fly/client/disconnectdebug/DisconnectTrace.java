package people.fly.client.disconnectdebug;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class DisconnectTrace {
	private final ArrayList<SignalEntry> signals = new ArrayList<>();
	private final IdentityHashMap<Throwable, Boolean> seenExceptions = new IdentityHashMap<>();
	private final EnumMap<StageKey, Long> stages = new EnumMap<>(StageKey.class);
	private long nextSequence;
	private long firstEventNanos;
	private boolean disconnectRequested;
	private boolean timingsFrozen;
	private long frozenAtNanos;
	private boolean attachedToScreen;

	public synchronized void addSignal(SignalKind kind, String detail) {
		long now = System.nanoTime();
		if (firstEventNanos == 0L) {
			firstEventNanos = now;
		}
		signals.add(new SignalEntry(now, kind, detail, nextSequence++));
	}

	public synchronized long addExceptionSignalOnce(Throwable cause, SignalKind kind, String detail) {
		if (cause != null) {
			if (seenExceptions.containsKey(cause)) {
				return 0L;
			}
			seenExceptions.put(cause, Boolean.TRUE);
		}
		long now = System.nanoTime();
		if (firstEventNanos == 0L) {
			firstEventNanos = now;
		}
		signals.add(new SignalEntry(now, kind, detail, nextSequence++));
		return now;
	}

	public synchronized void markDisconnectRequested(String reason) {
		disconnectRequested = true;
		addSignal(SignalKind.DISCONNECT_REQUESTED, reason);
	}

	public synchronized boolean isDisconnectRequested() {
		return disconnectRequested;
	}

	public synchronized void markStage(StageKey key) {
		markStage(key, System.nanoTime());
	}

	public synchronized void markStage(StageKey key, long nanoTime) {
		if (timingsFrozen || key == null) {
			return;
		}
		if (firstEventNanos == 0L) {
			firstEventNanos = nanoTime;
		}
		stages.putIfAbsent(key, nanoTime);
	}

	public synchronized void freezeTimings() {
		if (timingsFrozen) {
			return;
		}
		timingsFrozen = true;
		long now = System.nanoTime();
		if (firstEventNanos == 0L) {
			firstEventNanos = now;
		}
		stages.putIfAbsent(StageKey.SCREEN_SHOWN, now);
		frozenAtNanos = now;
	}

	public synchronized boolean isTimingsFrozen() {
		return timingsFrozen;
	}

	public synchronized long frozenAtNanos() {
		return frozenAtNanos;
	}

	public synchronized long firstEventNanos() {
		return firstEventNanos;
	}

	public synchronized void markAttachedToScreen() {
		attachedToScreen = true;
	}

	public synchronized boolean isAttachedToScreen() {
		return attachedToScreen;
	}

	public synchronized List<SignalEntry> signalsSnapshot() {
		return List.copyOf(signals);
	}

	public synchronized Map<StageKey, Long> stagesSnapshot() {
		return Collections.unmodifiableMap(new EnumMap<>(stages));
	}
}
