package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.util.Arrays;
import java.util.logging.Logger;

/** Avoids cloning the facing enum in four verified read-only model rendering paths. */
final class RenderFacingTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.RenderFacing");
    private static final String HASH = "2fc56d8b517d11cde375f4fbd14a0889b1795b7c9a0ef4dfd8539e1a805f444d";
    private static final String FIELD = "legacycore$modelFaces";
    private static final String MODEL = "(Ladq;Lboq;Lafh;Lcj;Lbfd;Z)Z";

    private static int target(String method, String desc) {
        if ("a".equals(method) && MODEL.equals(desc)) return 0;
        if ("b".equals(method) && MODEL.equals(desc)) return 1;
        if ("a".equals(method) && "(Lafh;[ILcq;[FLjava/util/BitSet;)V".equals(desc)) return 2;
        if ("a".equals(method) && "(Lboq;FFFF)V".equals(desc)) return 3;
        return -1;
    }

    @Override public byte[] transform(String name, byte[] input) {
        if (!"bgf".equals(name)) return null;
        if (!VanillaFingerprint.matches(input, HASH)) {
            LOG.warning("Model facing optimization skipped: unverified client fingerprint");
            return null;
        }
        try {
            ClassReader reader = new ClassReader(input);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final int[] calls = new int[4];
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String method, String desc,
                        String sig, String[] ex) {
                    if ("<clinit>".equals(method)) throw new IllegalStateException("Unexpected class initializer");
                    MethodVisitor mv = super.visitMethod(access, method, desc, sig, ex);
                    final int target = target(method, desc);
                    if (target < 0) return mv;
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override public void visitMethodInsn(int op, String owner, String method,
                                String desc, boolean itf) {
                            if (op == Opcodes.INVOKESTATIC && "cq".equals(owner)
                                    && "values".equals(method) && "()[Lcq;".equals(desc)) {
                                calls[target]++;
                                super.visitFieldInsn(Opcodes.GETSTATIC, "bgf", FIELD, "[Lcq;");
                            } else super.visitMethodInsn(op, owner, method, desc, itf);
                        }
                    };
                }
                @Override public void visitEnd() {
                    super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL |
                        Opcodes.ACC_SYNTHETIC, FIELD, "[Lcq;", null, null).visitEnd();
                    MethodVisitor mv = super.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
                    mv.visitCode();
                    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "cq", "values", "()[Lcq;", false);
                    mv.visitFieldInsn(Opcodes.PUTSTATIC, "bgf", FIELD, "[Lcq;");
                    mv.visitInsn(Opcodes.RETURN);
                    mv.visitMaxs(0, 0);
                    mv.visitEnd();
                    super.visitEnd();
                }
            }, 0);
            if (!Arrays.equals(calls, new int[]{2,1,6,1})) return null;
            byte[] result = writer.toByteArray();
            LOG.info("Installed read-only model facing snapshot (10 clone sites)");
            return result;
        } catch (RuntimeException failure) {
            LOG.log(java.util.logging.Level.WARNING, "Model facing optimization skipped", failure);
            return null;
        }
    }
}
