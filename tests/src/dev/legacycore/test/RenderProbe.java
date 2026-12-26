package dev.legacycore.test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

/** Local-only tests on genuine client classes without launching Minecraft or GL. */
public final class RenderProbe {
    public static void main(String[] args) throws Exception {
        Class<?> font = Class.forName("avn");
        Method cached = font.getMethod("a", String.class);
        Method uncached = font.getDeclaredMethod("legacycore$uncachedWidth", String.class);
        uncached.setAccessible(true);

        // Allocate headlessly for width-only tests; no rendering, textures or constructor side effects.
        Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafeType.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        Object unsafe = singleton.get(null);
        Method allocate = unsafeType.getMethod("allocateInstance", Class.class);
        Object first = allocate.invoke(unsafe, font), second = allocate.invoke(unsafe, font);
        setup(font, first, 3);
        setup(font, second, 7);

        String[] cases = {null, "", "short", "ordinary text", "\u00a7lBold text", "\u00a7cRed \u00a7rreset",
            "Unicode \u03a9\u4e2d\u0105", "collisionAa", "collisionBB", "RTL \u05d0\u05d1 text"};
        for (String value : cases) {
            compare(cached, uncached, first, value);
            compare(cached, uncached, first, value);
            compare(cached, uncached, second, value);
        }
        Random random = new Random(42);
        for (int i = 0; i < 2500; i++) {
            StringBuilder sb = new StringBuilder("width-test-");
            for (int k = 0; k < 15; k++) sb.append((char) (32 + random.nextInt(95)));
            String text = sb.toString();
            compare(cached, uncached, first, text);
            compare(cached, uncached, first, new String(text));
        }
        String text = "invalidation-test";
        compare(cached, uncached, first, text);
        font.getMethod("a", boolean.class).invoke(first, true);
        compare(cached, uncached, first, text);
        font.getMethod("a", boolean.class).invoke(first, false);
        compare(cached, uncached, first, text);
        font.getMethod("b", boolean.class).invoke(first, true);
        compare(cached, uncached, first, text);

        font.getMethod("a", boolean.class).invoke(first, false);
        int before = (Integer) cached.invoke(first, text);
        setup(font, first, 20);
        int fresh = (Integer) uncached.invoke(first, text);
        if (fresh == before || (Integer) cached.invoke(first, text) != before)
            throw new AssertionError("Expected a genuine cache hit before synthetic invalidation");
        font.getMethod("a", boolean.class).invoke(first, false);
        compare(cached, uncached, first, text);

        // This verifies the actual agent-installed wrappers and JVM bytecode verification.
        Class<?> chunk = Class.forName("bht", false, ClassLoader.getSystemClassLoader());
        Class<?> dispatcher = Class.forName("bho", false, ClassLoader.getSystemClassLoader());
        Class<?> generator = Class.forName("bhn", false, ClassLoader.getSystemClassLoader());
        Class<?> buffer = Class.forName("bfd", false, ClassLoader.getSystemClassLoader());
        Class<?> vertex = Class.forName("bmt", false, ClassLoader.getSystemClassLoader());
        chunk.getDeclaredMethod("legacycore$chunkWork0", float.class, float.class, float.class, generator);
        chunk.getDeclaredMethod("legacycore$chunkWork1", float.class, float.class, float.class, generator);
        dispatcher.getDeclaredMethod("legacycore$chunkWork2", buffer, int.class, chunk);
        dispatcher.getDeclaredMethod("legacycore$chunkWork3", buffer, vertex);
        if (dispatcher.getDeclaredMethod("legacycore$chunkWork4", long.class).getReturnType() != boolean.class ||
            dispatcher.getDeclaredMethod("a", long.class).getReturnType() != boolean.class)
            throw new AssertionError("Upload drain must preserve boolean return type");
        System.out.println("PASS: genuine client font width parity and chunk profiling wrappers");
    }

    private static void setup(Class<?> font, Object renderer, int base) throws Exception {
        Field widths = font.getDeclaredField("d");
        widths.setAccessible(true);
        int[] values = new int[256];
        for (int i = 0; i < values.length; i++) values[i] = base + i % 5;
        widths.set(renderer, values);
        Field glyphs = font.getDeclaredField("e");
        glyphs.setAccessible(true);
        byte[] glyph = new byte[65536];
        java.util.Arrays.fill(glyph, (byte) 7);
        glyphs.set(renderer, glyph);
    }

    private static void compare(Method cached, Method uncached, Object renderer, String input) throws Exception {
        Object expected = uncached.invoke(renderer, input);
        Object actual = cached.invoke(renderer, input);
        if (!expected.equals(actual)) throw new AssertionError("Width mismatch: " + input);
    }
}

