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
        if(Boolean.getBoolean("legacycore.benchmarkFont"))benchmark(cached,uncached,first);
    }

    private static void benchmark(Method cached,Method uncached,Object renderer)throws Exception{
        var lookup=java.lang.invoke.MethodHandles.lookup();
        var type=java.lang.invoke.MethodType.methodType(int.class,Object.class,String.class);
        var fast=lookup.unreflect(cached).asType(type);
        var plain=lookup.unreflect(uncached).asType(type);
        String[] repeated=new String[64],unique=new String[8192];
        for(int i=0;i<repeated.length;i++)repeated[i]="Scoreboard label number "+i;
        for(int i=0;i<unique.length;i++)unique[i]="Distinct chat and interface message "+i;
        try{
            for(String[] data:new String[][]{repeated,unique}){
                String name=data==repeated?"repeated":"high-cardinality";
                for(int round=0;round<3;round++){
                    if(round%2==0){
                        measureFont(name,round,"plain",plain,renderer,data);
                        measureFont(name,round,"cached",fast,renderer,data);
                    }else{
                        measureFont(name,round,"cached",fast,renderer,data);
                        measureFont(name,round,"plain",plain,renderer,data);
                    }
                }
            }
        }catch(Throwable failure){throw new IllegalStateException(failure);}
    }
    private static void measureFont(String mode,int round,String variant,java.lang.invoke.MethodHandle fn,Object renderer,String[] texts)throws Throwable{
        int checksum=0;int mask=texts.length-1;
        for(int i=0;i<100_000;i++)checksum+=(int)fn.invokeExact(renderer,texts[i&mask]);
        long start=System.nanoTime();
        for(int i=0;i<500_000;i++)checksum+=(int)fn.invokeExact(renderer,texts[i&mask]);
        System.out.printf(java.util.Locale.ROOT,"FONT BENCHMARK: %s %d %s %.1f ns/op checksum %d%n",mode,round+1,variant,(System.nanoTime()-start)/500_000.0,checksum);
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


