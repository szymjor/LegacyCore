package dev.legacycore.bootstrap;

import java.util.Arrays;

public final class RenderModuleUnitTest {
    public static void main(String[] args) {
        FontWidthCache.Cache cache = new FontWidthCache.Cache();
        Object first = new Object(), second = new Object();
        String a = "collisionAa", b = "collisionBB";
        if (a.hashCode() != b.hashCode()) throw new AssertionError("Expected collision");
        if (cache.lookup(first, a, 1) != FontWidthCache.MISS) throw new AssertionError();
        cache.remember(first, a, 42, 1);
        if (cache.lookup(first, a, 1) != 42 || cache.lookup(first, b, 1) != FontWidthCache.MISS)
            throw new AssertionError("Cache collision incorrectly reused width");
        cache.remember(first, b, 23, 1);
        if (cache.lookup(first, a, 1) != FontWidthCache.MISS || cache.lookup(first, b, 1) != 23)
            throw new AssertionError("Cache replacement incorrect");
        if (cache.lookup(second, b, 1) != FontWidthCache.MISS) throw new AssertionError("Renderer isolation");
        cache.remember(second, b, 50, 1);
        if (cache.lookup(second, b, 2) != FontWidthCache.MISS) throw new AssertionError("Epoch invalidation");
        cache.remember(second, b, 50, 1);
        if (cache.lookup(second, b, 2) != FontWidthCache.MISS) throw new AssertionError("Stale write");
        ChunkProfiler.Counter counter = new ChunkProfiler.Counter();
        counter.add(15);
        counter.add(30);
        if (!Arrays.equals(counter.drain(), new long[]{2,45,30,0,0,0}) ||
            !Arrays.equals(counter.drain(), new long[]{0,0,0,0,0,0})) throw new AssertionError("Counter aggregation");
        counter.add(1_999_999);
        counter.add(2_000_000);
        counter.add(8_000_000);
        counter.add(16_000_000);
        if (!Arrays.equals(counter.drain(), new long[]{4,27_999_999,16_000_000,3,2,1}))
            throw new AssertionError("Slow-call thresholds");
        Thread current = Thread.currentThread();
        Thread sameName = new Thread(current.getName());
        if (ChunkProfiler.group(current, null) != 2 || ChunkProfiler.group(current, current) != 0 ||
            ChunkProfiler.group(sameName, current) != 1) throw new AssertionError("Thread classification");
        ChunkFloodQueue queue = ChunkFloodQueue.create();
        java.util.ArrayDeque<Integer> expected = new java.util.ArrayDeque<>();
        java.util.Random random = new java.util.Random(42);
        for (int i = 0; i < 40000; i++) {
            if (expected.isEmpty() || (expected.size() < 4096 && random.nextInt(3) != 0)) {
                if (!queue.add(i)) throw new AssertionError("Queue add");
                expected.add(i);
            } else if (queue.poll() != expected.remove()) throw new AssertionError("Queue FIFO");
        }
        while (!expected.isEmpty())
            if (queue.poll() != expected.remove()) throw new AssertionError("Queue FIFO on drain");
        if (!queue.isEmpty()) throw new AssertionError("Queue empty");
        String preset = "legacycore.clientOptimizations";
        String feature = "legacycore.chunkVisibilityQueue";
        String oldPreset = System.getProperty(preset), oldFeature = System.getProperty(feature);
        try {
            System.clearProperty(preset);
            System.clearProperty(feature);
            if (ClientOptimizationOptions.enabled("chunkVisibilityQueue")) throw new AssertionError("Default off");
            System.setProperty(preset, "true");
            if (!ClientOptimizationOptions.enabled("chunkVisibilityQueue")) throw new AssertionError("Preset");
            System.setProperty(feature, "false");
            if (ClientOptimizationOptions.enabled("chunkVisibilityQueue")) throw new AssertionError("Explicit override");
            System.setProperty(preset, "false");
            System.setProperty(feature, "true");
            if (!ClientOptimizationOptions.enabled("chunkVisibilityQueue")) throw new AssertionError("Independent opt-in");
        } finally {
            if (oldPreset == null) System.clearProperty(preset); else System.setProperty(preset, oldPreset);
            if (oldFeature == null) System.clearProperty(feature); else System.setProperty(feature, oldFeature);
        }
        if (new ChunkVisibilityTransformer().transform("bhw", new byte[]{0}) != null ||
            new RenderFacingTransformer().transform("bgf", new byte[]{0}) != null)
            throw new AssertionError("Unknown class fingerprint must fail open");
        System.out.println("PASS: bounded cache, chunk aggregation, primitive FIFO, preset and fingerprint checks");
    }
}



