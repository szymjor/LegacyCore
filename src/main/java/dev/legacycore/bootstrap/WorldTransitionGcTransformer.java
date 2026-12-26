package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.logging.Logger;

/** Opt-in: omit one explicit GC request on the verified vanilla client world transition. */
final class WorldTransitionGcTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.WorldGC");
    private static final String CLIENT_SHA256 = "430a17aa1911bcd0251aa4dcecb013b6c5b251bb5d0122c7305de0e36dc33e82";

    @Override public byte[] transform(String name, byte[] input) {
        if (!"ave".equals(name)) return null;
        try {
            if (!CLIENT_SHA256.equals(digest(input))) {
                LOG.warning("World transition GC patch skipped: unverified client fingerprint");
                return null;
            }
            ClassReader reader = new ClassReader(input);
            ClassWriter writer = new ClassWriter(reader, 0);
            final int[] removed = {0};
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String method, String descriptor,
                        String signature, String[] exceptions) {
                    MethodVisitor delegate = super.visitMethod(access, method, descriptor, signature, exceptions);
                    if (!"a".equals(method) || !"(Lbdb;Ljava/lang/String;)V".equals(descriptor)) return delegate;
                    return new MethodVisitor(Opcodes.ASM9, delegate) {
                        @Override public void visitMethodInsn(int opcode, String owner, String methodName,
                                String desc, boolean isInterface) {
                            if (opcode == Opcodes.INVOKESTATIC && "java/lang/System".equals(owner)
                                    && "gc".equals(methodName) && "()V".equals(desc) && !isInterface) {
                                removed[0]++;
                                return;
                            }
                            super.visitMethodInsn(opcode, owner, methodName, desc, isInterface);
                        }
                    };
                }
            }, 0);
            if (removed[0] != 1) {
                LOG.warning("World transition GC patch skipped: unexpected call count");
                return null;
            }
            byte[] result = writer.toByteArray();
            LOG.info("Installed world transition GC patch (one explicit request omitted)");
            return result;
        } catch (RuntimeException | NoSuchAlgorithmException failure) {
            LOG.log(java.util.logging.Level.WARNING, "World transition GC patch skipped", failure);
            return null;
        }
    }

    private static String digest(byte[] bytes) throws NoSuchAlgorithmException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte value : hash) {
            hex.append(Character.forDigit((value & 255) >>> 4, 16));
            hex.append(Character.forDigit(value & 15, 16));
        }
        return hex.toString();
    }
}
