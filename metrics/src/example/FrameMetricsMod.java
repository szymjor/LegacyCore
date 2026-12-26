package example;

import dev.legacycore.api.*;
import java.util.Arrays;
import java.util.Locale;

/** Opt-in diagnostics: log one non-overlapping sample window every 240 frame intervals. */
public final class FrameMetricsMod implements Mod {
    private final long[] samples = new long[240];
    private int count;
    private long ticks;

    @Override public void initialize(ModContext context) {
        context.events().subscribe(ClientTickEvent.class, event -> ticks++);
        context.events().subscribe(FrameEvent.class, event -> {
            samples[count++] = event.intervalNanos();
            if (count != samples.length) return;
            long total = 0;
            for (long sample : samples) total += sample;
            Arrays.sort(samples);
            context.logger().info(String.format(Locale.ROOT,
                "Frame window: %d intervals | %.1f FPS | mean %.2f ms | p95 %.2f ms | p99 %.2f ms | max %.2f ms | ticks %d",
                count, count * 1_000_000_000.0 / total, total / (count * 1_000_000.0),
                percentile(0.95), percentile(0.99), samples[count - 1] / 1_000_000.0, ticks));
            count = 0;
            ticks = 0;
        });
        context.logger().info("Frame metrics enabled; waiting for client frames");
    }

    private double percentile(double p) {
        return samples[(int)Math.ceil(p * count) - 1] / 1_000_000.0;
    }
}
