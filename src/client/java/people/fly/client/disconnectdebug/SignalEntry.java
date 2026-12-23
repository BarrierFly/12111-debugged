package people.fly.client.disconnectdebug;

public record SignalEntry(long nanoTime, SignalKind kind, String detail, long sequence) {
}
