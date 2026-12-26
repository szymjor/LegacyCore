package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.util.logging.Logger;

/** Exact-result cache around the unchanged vanilla width calculation. */
final class FontWidthTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Font");
    private static final String HASH = "d1092797a39004c32b695bb47c1414ce9a83efab0f187a1bce22d9120125d624";
    private static final String CACHE = "dev/legacycore/bootstrap/FontWidthCache";
    private static final String DESC = "(Ljava/lang/String;)I";
    private static final String ORIGINAL = "legacycore$uncachedWidth";

    @Override public byte[] transform(String name, byte[] input) {
        if (!"avn".equals(name)) return null;
        if (!VanillaFingerprint.matches(input, HASH)) {
            LOG.warning("Font width cache skipped: unverified client fingerprint");
            return null;
        }
        try {
            ClassReader reader = new ClassReader(input);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final int[] found = {0, 0};
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String method, String desc,
                        String signature, String[] exceptions) {
                    if ("a".equals(method) && DESC.equals(desc)) {
                        found[0]++;
                        MethodVisitor wrapper = super.visitMethod(access, method, desc, signature, exceptions);
                        writeWrapper(wrapper);
                        return super.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, ORIGINAL,
                            desc, signature, exceptions);
                    }
                    MethodVisitor delegate = super.visitMethod(access, method, desc, signature, exceptions);
                    // Resource reload, Unicode and bidi setting changes.
                    boolean invalidate = ("a".equals(method) && ("(Lbni;)V".equals(desc) || "(Z)V".equals(desc)))
                        || ("b".equals(method) && "(Z)V".equals(desc));
                    if (!invalidate) return delegate;
                    found[1]++;
                    return new MethodVisitor(Opcodes.ASM9, delegate) {
                        @Override public void visitCode() {
                            super.visitCode();
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, CACHE, "invalidate", "()V", false);
                        }
                        @Override public void visitInsn(int opcode) {
                            if (opcode == Opcodes.RETURN)
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, CACHE, "invalidate", "()V", false);
                            super.visitInsn(opcode);
                        }
                    };
                }
            }, 0);
            if (found[0] != 1 || found[1] != 3) return null;
            byte[] result = writer.toByteArray();
            LOG.info("Installed bounded font width cache (1024 entries per render thread)");
            return result;
        } catch (RuntimeException failure) {
            LOG.log(java.util.logging.Level.WARNING, "Font width cache skipped", failure);
            return null;
        }
    }

    private static void writeWrapper(MethodVisitor mv) {
        Label miss = new Label();
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, CACHE, "lookup", "(Ljava/lang/Object;Ljava/lang/String;)I", false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn(Integer.MIN_VALUE);
        mv.visitJumpInsn(Opcodes.IF_ICMPEQ, miss);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitLabel(miss);
        mv.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{Opcodes.INTEGER});
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "avn", ORIGINAL, DESC, false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, CACHE, "remember", "(ILjava/lang/Object;Ljava/lang/String;)V", false);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }
}
