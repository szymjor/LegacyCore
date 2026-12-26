package example;

import dev.legacycore.api.*;
import java.util.Arrays;
import java.util.Locale;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;

/** Opt-in diagnostics: log one non-overlapping sample window every 240 frame intervals. */
public final class FrameMetricsMod implements Mod {
    private final long[] samples = new long[240];
    private int count;
    private long ticks;
    private long previousGcCount;
    private long previousGcMillis;
    private List<GarbageCollectorMXBean> collectors;

    @Override public void initialize(ModContext context) {
        collectors = ManagementFactory.getGarbageCollectorMXBeans();
        previousGcCount = gcTotal(false);
        previousGcMillis = gcTotal(true);
        context.events().subscribe(ClientTickEvent.class, event -> ticks++);
        context.events().subscribe(FrameEvent.class, event -> {
            samples[count++] = event.intervalNanos();
            if (count != samples.length) return;
            long total = 0;
            int h16 = 0, h33 = 0, h50 = 0;
            for (long sample : samples) {
                total += sample;
                if (sample > 16_666_667L) h16++;
                if (sample > 33_333_333L) h33++;
                if (sample > 50_000_000L) h50++;
            }
            long gcCount = gcTotal(false), gcMillis = gcTotal(true);
            Runtime runtime = Runtime.getRuntime();
            long heapMiB = (runtime.totalMemory() - runtime.freeMemory()) / 1048576L;
            Arrays.sort(samples);
            context.logger().info(String.format(Locale.ROOT,
                "Frame window: %d intervals | %.1f FPS | mean %.2f ms | p95 %.2f ms | p99 %.2f ms | max %.2f ms | ticks %d | hitches >16.7/33.3/50 ms %d/%d/%d | heap %d MiB | GC count %d | GC time %d ms",
                count, count * 1_000_000_000.0 / total, total / (count * 1_000_000.0),
                percentile(0.95), percentile(0.99), samples[count - 1] / 1_000_000.0, ticks, h16, h33, h50, heapMiB,
                delta(gcCount, previousGcCount), delta(gcMillis, previousGcMillis)));
            previousGcCount = gcCount;
            previousGcMillis = gcMillis;
            count = 0;
            ticks = 0;
        });
        context.logger().info("Frame metrics enabled; waiting for client frames");
    }

    private long gcTotal(boolean time) {
        long total = 0;
        for (GarbageCollectorMXBean collector : collectors) {
            long value = time ? collector.getCollectionTime() : collector.getCollectionCount();
            if (value < 0) return -1;
            total += value;
        }
        return total;
    }

    private static long delta(long now, long previous) {
        return now < 0 || previous < 0 || now < previous ? -1 : now - previous;
    }

    private double percentile(double p) {
        return samples[(int)Math.ceil(p * count) - 1] / 1_000_000.0;
    }
}
