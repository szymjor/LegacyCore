package dev.legacycore.bootstrap;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

/** Bounded, per-render-thread cache of exact vanilla width results. */
public final class FontWidthCache {
    public static final int MISS = Integer.MIN_VALUE;
    private static final AtomicLong GENERATION = new AtomicLong();
    private static final ThreadLocal<Cache> CACHES = ThreadLocal.withInitial(Cache::new);
    private FontWidthCache() {}

    public static void invalidate() {
        GENERATION.incrementAndGet();
    }

    private static boolean eligible(Object renderer, String text) {
        return renderer.getClass().getName().equals("avn") && text != null
            && text.length() >= 8 && text.length() <= 128;
    }

    public static int lookup(Object renderer, String text) {
        if (!eligible(renderer, text)) return MISS;
        return CACHES.get().lookup(renderer, text, GENERATION.get());
    }

    public static void remember(int width, Object renderer, String text) {
        if (!eligible(renderer, text)) return;
        CACHES.get().remember(renderer, text, width, GENERATION.get());
    }

    static final class Cache {
        static final int CAPACITY = 1024;
        private final String[] keys = new String[CAPACITY];
        private final int[] widths = new int[CAPACITY];
        private WeakReference<Object> owner = new WeakReference<>(null);
        private long generation = Long.MIN_VALUE;

        int lookup(Object renderer, String text, long epoch) {
            if (owner.get() != renderer || generation != epoch) {
                Arrays.fill(keys, null);
                owner = new WeakReference<>(renderer);
                generation = epoch;
            }
            int slot = slot(text);
            return text.equals(keys[slot]) ? widths[slot] : MISS;
        }

        void remember(Object renderer, String text, int width, long epoch) {
            // Do not store a result computed across an invalidation or renderer change.
            if (owner.get() != renderer || generation != epoch) return;
            int slot = slot(text);
            widths[slot] = width;
            keys[slot] = text;
        }

        private int slot(String value) {
            int hash = value.hashCode();
            return (hash ^ (hash >>> 16)) & (CAPACITY - 1);
        }
    }
}
