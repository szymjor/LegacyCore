package dev.legacycore.bootstrap;

import java.util.Locale;
import java.util.logging.Logger;

/** Optional elapsed time of completed client chunk render work, not GPU timings. */
public final class ChunkProfiler {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Chunks");
    private static final String[] NAMES = {"rebuild", "resort", "display-list upload", "VBO upload"};
    private static final Counter[] COUNTERS = {new Counter(), new Counter(), new Counter(), new Counter()};
    private static long nextReport;
    private ChunkProfiler() {}

    public static void record(int phase, long started) {
        long elapsed = System.nanoTime() - started;
        if (elapsed < 0) return;
        COUNTERS[phase].add(elapsed);
    }

    static void reportIfDue() {
        long now = System.nanoTime();
        if (nextReport != 0 && now - nextReport < 0) return;
        nextReport = now + 2_000_000_000L;
        StringBuilder report = new StringBuilder("Chunk profile (completed work): ");
        boolean any = false;
        for (int i = 0; i < COUNTERS.length; i++) {
            long[] sample = COUNTERS[i].drain();
            if (sample[0] == 0) continue;
            if (any) report.append(" | ");
            any = true;
            report.append(String.format(Locale.ROOT, "%s count %d total %.2f ms mean %.2f ms max %.2f ms",
                NAMES[i], sample[0], sample[1] / 1e6, sample[1] / (sample[0] * 1e6), sample[2] / 1e6));
        }
        if (any) LOG.info(report.toString());
    }

    static final class Counter {
        private long count, total, max;
        synchronized void add(long elapsed) {
            count++;
            total += elapsed;
            max = Math.max(max, elapsed);
        }
        synchronized long[] drain() {
            long[] sample = {count, total, max};
            count = total = max = 0;
            return sample;
        }
    }
}
