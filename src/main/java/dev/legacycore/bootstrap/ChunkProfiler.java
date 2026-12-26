package dev.legacycore.bootstrap;

import java.util.Locale;
import java.util.logging.Logger;

/** Optional elapsed time of completed client chunk render work, not GPU timings. */
public final class ChunkProfiler {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Chunks");
    private static final String[] NAMES = {"rebuild", "resort", "display-list upload", "VBO upload", "upload drain"};
    private static final String[] GROUPS = {"client", "other", "unclassified"};
    private static final Counter[][] COUNTERS = new Counter[GROUPS.length][NAMES.length];
    static {
        for (Counter[] group : COUNTERS)
            for (int i = 0; i < group.length; i++) group[i] = new Counter();
    }
    private static volatile Thread clientThread;
    private static long nextReport;
    private ChunkProfiler() {}

    static int group(Thread current, Thread client) {
        return client == null ? 2 : current == client ? 0 : 1;
    }

    public static void record(int phase, long started) {
        long elapsed = System.nanoTime() - started;
        if (elapsed < 0) return;
        COUNTERS[group(Thread.currentThread(), clientThread)][phase].add(elapsed);
    }

    /** Called only by the client frame hook. */
    static void reportIfDue() {
        clientThread = Thread.currentThread();
        long now = System.nanoTime();
        if (nextReport != 0 && now - nextReport < 0) return;
        nextReport = now + 2_000_000_000L;
        for (int g = 0; g < GROUPS.length; g++) {
            StringBuilder report = new StringBuilder("Chunk profile (completed work, " + GROUPS[g] + "): ");
            boolean any = false;
            for (int i = 0; i < NAMES.length; i++) {
                long[] sample = COUNTERS[g][i].drain();
                if (sample[0] == 0) continue;
                if (any) report.append(" | ");
                any = true;
                report.append(String.format(Locale.ROOT,
                    "%s count %d total %.2f ms mean %.2f ms max %.2f ms >=2ms %d >=8ms %d >=16ms %d",
                    NAMES[i], sample[0], sample[1] / 1e6, sample[1] / (sample[0] * 1e6),
                    sample[2] / 1e6, sample[3], sample[4], sample[5]));
            }
            if (any) LOG.info(report.toString());
        }
    }

    static final class Counter {
        private long count, total, max, slow2, slow8, slow16;
        synchronized void add(long elapsed) {
            count++;
            total += elapsed;
            max = Math.max(max, elapsed);
            if (elapsed >= 2_000_000L) slow2++;
            if (elapsed >= 8_000_000L) slow8++;
            if (elapsed >= 16_000_000L) slow16++;
        }
        synchronized long[] drain() {
            long[] sample = {count, total, max, slow2, slow8, slow16};
            count = total = max = slow2 = slow8 = slow16 = 0;
            return sample;
        }
    }
}
