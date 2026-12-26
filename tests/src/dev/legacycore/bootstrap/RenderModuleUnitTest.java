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
        if (!Arrays.equals(counter.drain(), new long[]{2,45,30}) ||
            !Arrays.equals(counter.drain(), new long[]{0,0,0})) throw new AssertionError("Counter aggregation");
        System.out.println("PASS: bounded cache collision, owner, invalidation and chunk aggregation");
    }
}
