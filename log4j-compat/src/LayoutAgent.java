package dev.legacycore.log4j;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.MessageDigest;
import java.security.ProtectionDomain;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Restores one removed ABI overload on the pinned candidate only. No game or Authlib class is modified. */
public final class LayoutAgent {
    private static final String TARGET = "org/apache/logging/log4j/core/layout/PatternLayout";
    private static final String HASH = "da78a55897de49429f502998d6ba67f90e1de4657d05b9d7548d0fc4d0a1b8f7";
    private static final String DESC = "(Ljava/lang/String;Lorg/apache/logging/log4j/core/config/Configuration;Lorg/apache/logging/log4j/core/pattern/RegexReplacement;Ljava/lang/String;Ljava/lang/String;)L" + TARGET + ";";
    public static void premain(String args, Instrumentation inst) throws Exception {
        var patched = new java.util.concurrent.atomic.AtomicBoolean();
        inst.addTransformer(new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader loader, String name, Class<?> previous, ProtectionDomain domain, byte[] input) {
                if (!TARGET.equals(name) || previous != null || loader != ClassLoader.getSystemClassLoader()) return null;
                try {
                    String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
                    if (!HASH.equals(digest)) throw new IllegalStateException("Unexpected PatternLayout fingerprint: " + digest);
                    ClassReader reader = new ClassReader(input);
                    ClassWriter writer = new ClassWriter(reader, 0);
                    reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                        @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                            if (name.equals("createLayout") && DESC.equals(descriptor)) throw new IllegalStateException("Legacy overload already exists");
                            return super.visitMethod(access, name, descriptor, signature, exceptions);
                        }
                        @Override public void visitEnd() {
                            MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "createLayout", DESC, null, null);
                            m.visitCode();
                            for (int i=0; i<5; i++) m.visitVarInsn(Opcodes.ALOAD, i);
                            m.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/legacycore/log4j/LayoutBridge", "create", DESC, false);
                            m.visitInsn(Opcodes.ARETURN);
                            m.visitMaxs(5, 5);
                            m.visitEnd();
                            super.visitEnd();
                        }
                    }, 0);
                    System.err.println("LegacyCore: pinned Log4j layout overload restored");
                    byte[] output = writer.toByteArray();
                    patched.set(true);
                    return output;
                } catch (Exception e) {
                    System.err.println("LegacyCore: Log4j compatibility verification failed: " + e);
                    return null; // premain checks successful transformation and fails closed
                }
            }
        });
        // Force and verify the ABI at startup, rather than silently ignoring a skipped transformer.
        Class<?> layout = Class.forName(TARGET.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
        if (!patched.get()) throw new IllegalStateException("Pinned Log4j class was not transformed; refusing startup");
        layout.getMethod("createLayout", String.class,
            Class.forName("org.apache.logging.log4j.core.config.Configuration", false, layout.getClassLoader()),
            Class.forName("org.apache.logging.log4j.core.pattern.RegexReplacement", false, layout.getClassLoader()), String.class, String.class);
    }
}
