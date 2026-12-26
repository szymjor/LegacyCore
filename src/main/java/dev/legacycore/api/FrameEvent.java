package dev.legacycore.api;

/** Time between consecutive game-loop starts, including frame pacing and stalls. */
public final class FrameEvent {
    private final long intervalNanos;
    public FrameEvent(long intervalNanos) {
        if (intervalNanos <= 0) throw new IllegalArgumentException("Frame interval must be positive");
        this.intervalNanos = intervalNanos;
    }
    public long intervalNanos() { return intervalNanos; }
    public double intervalMillis() { return intervalNanos / 1_000_000.0; }
}
