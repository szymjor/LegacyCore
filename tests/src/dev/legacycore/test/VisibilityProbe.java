package dev.legacycore.test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;
import java.util.Set;

/** Compare actual vanilla and transformed visibility results in separate verified JVMs. */
public final class VisibilityProbe {
    public static void main(String[] args) throws Exception {
        boolean optimized = Boolean.getBoolean("legacycore.clientOptimizations");
        Class<?> graph = Class.forName("bhw");
        Class<?> faces = Class.forName("cq");
        Class<?> model = Class.forName("bgf");
        Class<?> visibility = Class.forName("bhx");
        Field occupied = graph.getDeclaredField("d");
        Field remaining = graph.getDeclaredField("f");
        Field matrix = visibility.getDeclaredField("b");
        occupied.setAccessible(true);
        remaining.setAccessible(true);
        matrix.setAccessible(true);
        Method compute = graph.getMethod("a");
        Method flood = graph.getDeclaredMethod("a", int.class);
        flood.setAccessible(true);
        if (optimized) {
            checkSnapshot(graph, "legacycore$visibilityFaces", faces);
            checkSnapshot(model, "legacycore$modelFaces", faces);
        }
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        Random random = new Random(0x1e6ac0L);
        for (int test = 0; test < 140; test++) {
            BitSet mask = new BitSet(4096);
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, z = (i >> 4) & 15, y = (i >> 8) & 15;
                boolean solid;
                switch (test) {
                    case 0: solid = false; break;
                    case 1: solid = true; break;
                    case 2: solid = x == 8; break;
                    case 3: solid = y == 8 && x != 7; break;
                    case 4: solid = (x + y + z) % 2 == 0; break;
                    case 5: solid = x != 7 || z != 7; break;
                    default: solid = random.nextInt(100) < (test % 99 + 1);
                }
                if (solid) mask.set(i);
            }
            Object g = graph.getConstructor().newInstance();
            ((BitSet) occupied.get(g)).or(mask);
            remaining.setInt(g, 4096 - mask.cardinality());
            Object result = compute.invoke(g);
            digest.update(((BitSet) matrix.get(result)).toByteArray());
            digest.update((byte) 0xff);
            digest.update(((BitSet) occupied.get(g)).toByteArray());

            // Exercise the same BFS directly, including empty chunks that vanilla short-circuits.
            int seed = mask.nextClearBit(0);
            if (seed < 4096) {
                Object f = graph.getConstructor().newInstance();
                ((BitSet) occupied.get(f)).or(mask);
                remaining.setInt(f, 4096 - mask.cardinality());
                Set<?> found = (Set<?>) flood.invoke(f, seed);
                int bits = 0;
                for (Object face : found) bits |= 1 << ((Enum<?>) face).ordinal();
                digest.update((byte) bits);
                digest.update(((BitSet) occupied.get(f)).toByteArray());
            }
            digest.update((byte) 0xfe);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format("%02x", b & 255));
        System.out.println("VISIBILITY DIGEST: " + hex);
        System.out.println("PASS: real visibility matrices, visited cells and model class verification");
        if (Boolean.getBoolean("legacycore.benchmarkVisibility")) benchmark(graph, occupied, remaining, compute, matrix);
    }

    /** Optional local microbenchmark; no pass/fail performance threshold. */
    private static void benchmark(Class<?> graph, Field occupied, Field remaining,
            Method compute, Field matrix) throws Exception {
        java.lang.management.ThreadMXBean standard = java.lang.management.ManagementFactory.getThreadMXBean();
        if (!(standard instanceof com.sun.management.ThreadMXBean)) return;
        com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) standard;
        if (!bean.isThreadAllocatedMemorySupported()) return;
        if (!bean.isThreadAllocatedMemoryEnabled()) bean.setThreadAllocatedMemoryEnabled(true);
        BitSet wall = new BitSet(4096);
        for (int i = 0; i < 4096; i++) if ((i & 15) == 8) wall.set(i);
        java.lang.reflect.Constructor<?> ctor = graph.getConstructor();
        int checksum = 0;
        long allocated = 0, started = 0;
        long thread = Thread.currentThread().threadId();
        int warmup = 300, count = 600;
        for (int i = 0; i < warmup + count; i++) {
            if (i == warmup) {
                allocated = bean.getThreadAllocatedBytes(thread);
                started = System.nanoTime();
            }
            Object g = ctor.newInstance();
            ((BitSet) occupied.get(g)).or(wall);
            remaining.setInt(g, 4096 - wall.cardinality());
            checksum += ((BitSet) matrix.get(compute.invoke(g))).cardinality();
        }
        long elapsed = System.nanoTime() - started;
        long bytes = bean.getThreadAllocatedBytes(thread) - allocated;
        System.out.printf(java.util.Locale.ROOT,
            "VISIBILITY BENCHMARK: %d iterations, %.1f us/op, %.0f bytes/op, checksum %d%n",
            count, elapsed / (count * 1000.0), bytes / (double) count, checksum);
    }

    private static void checkSnapshot(Class<?> owner, String name, Class<?> faces) throws Exception {
        Field field = owner.getDeclaredField(name);
        if (!Modifier.isPrivate(field.getModifiers()) || !Modifier.isStatic(field.getModifiers()) ||
                !Modifier.isFinal(field.getModifiers())) throw new AssertionError("Invalid snapshot field");
        field.setAccessible(true);
        Object[] expected = (Object[]) faces.getMethod("values").invoke(null);
        Object[] actual = (Object[]) field.get(null);
        if (!Arrays.equals(expected, actual) || actual == expected)
            throw new AssertionError("Facing snapshot differs from vanilla enum");
    }
}


