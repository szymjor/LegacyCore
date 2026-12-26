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
        System.out.println("PASS: bounded cache collision, owner, invalidation and chunk aggregation");
    }
}

