package dev.legacycore.test;

import dev.legacycore.api.ClassTransformer;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.objectweb.asm.*;

/** Checks the real local client resource and verifies the exact GC call delta. */
public final class WorldGcProbe {
    public static void main(String[] args) throws Exception {
        byte[] original;
        try (InputStream stream = WorldGcProbe.class.getResourceAsStream("/ave.class")) {
            if (stream == null) throw new AssertionError("Missing client");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int len;
            while ((len = stream.read(buffer)) != -1) out.write(buffer, 0, len);
            original = out.toByteArray();
        }
        java.lang.reflect.Constructor<?> ctor = Class.forName(
            "dev.legacycore.bootstrap.WorldTransitionGcTransformer").getDeclaredConstructor();
        ctor.setAccessible(true);
        ClassTransformer transformer = (ClassTransformer) ctor.newInstance();
        if (transformer.transform("other", original) != null) throw new AssertionError("Unexpected target");
        if (transformer.transform("ave", new byte[] {0}) != null) throw new AssertionError("Unknown fingerprint");
        byte[] changed = transformer.transform("ave", original);
        if (changed == null) throw new AssertionError("Expected patch");
        java.util.Map<String, Integer> before = calls(original);
        java.util.Map<String, Integer> after = calls(changed);
        if (!Integer.valueOf(1).equals(before.remove("a(Lbdb;Ljava/lang/String;)V"))
                || !before.equals(after)) throw new AssertionError("Unexpected GC call delta: " + after);
        Class.forName("ave", false, ClassLoader.getSystemClassLoader());
        System.out.println("PASS: verified client GC patch removes only the world transition call");
    }
    private static java.util.Map<String, Integer> calls(byte[] bytes) {
        java.util.Map<String, Integer> calls = new java.util.HashMap<>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitMethodInsn(int op, String owner, String method, String descriptor, boolean itf) {
                        if (op == Opcodes.INVOKESTATIC && "java/lang/System".equals(owner)
                                && "gc".equals(method) && "()V".equals(descriptor)) {
                            String key = name + desc;
                            calls.put(key, calls.getOrDefault(key, 0) + 1);
                        }
                    }
                };
            }
        }, 0);
        return calls;
    }
}
