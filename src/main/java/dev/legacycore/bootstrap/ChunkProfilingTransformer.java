package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.util.logging.Logger;

/** Wraps only verified client chunk rendering methods; never changes work scheduling. */
final class ChunkProfilingTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Chunks");

    @Override public byte[] transform(String name, byte[] input) {
        boolean chunk = "bht".equals(name);
        if (!chunk && !"bho".equals(name)) return null;
        String hash = chunk ? "7132b94b8608ea1b733a0eb76cbcdb8ebc75b27abac20793f733abdef739980a"
            : "55eb083cdc50f2f1794f8b7cd22ae677d3bdb62499f941adfbfed49cab378b31";
        if (!VanillaFingerprint.matches(input, hash)) {
            LOG.warning("Chunk profiling skipped: unverified client fingerprint " + name);
            return null;
        }
        try {
            ClassReader reader = new ClassReader(input);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final int[] found = {0, 0, 0, 0, 0};
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String method, String desc,
                        String signature, String[] exceptions) {
                    int phase = phase(chunk, method, desc);
                    if (phase < 0) return super.visitMethod(access, method, desc, signature, exceptions);
                    if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_NATIVE | Opcodes.ACC_ABSTRACT)) != 0)
                        throw new IllegalStateException("Unexpected chunk profiling method access");
                    found[phase]++;
                    String original = "legacycore$chunkWork" + phase;
                    MethodVisitor wrapper = super.visitMethod(access, method, desc, signature, exceptions);
                    writeWrapper(wrapper, name, original, desc, phase);
                    return super.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, original,
                        desc, signature, exceptions);
                }
            }, 0);
            if (chunk ? found[0] != 1 || found[1] != 1 : found[2] != 1 || found[3] != 1 || found[4] != 1) return null;
            byte[] result = writer.toByteArray();
            LOG.info("Installed chunk profiling in " + name);
            return result;
        } catch (RuntimeException failure) {
            LOG.log(java.util.logging.Level.WARNING, "Chunk profiling skipped", failure);
            return null;
        }
    }

    private static int phase(boolean chunk, String method, String desc) {
        if (chunk && "(FFFLbhn;)V".equals(desc)) {
            if ("a".equals(method)) return 1;
            if ("b".equals(method)) return 0;
        }
        if (!chunk && "a".equals(method)) {
            if ("(Lbfd;ILbht;)V".equals(desc)) return 2;
            if ("(Lbfd;Lbmt;)V".equals(desc)) return 3;
            if ("(J)Z".equals(desc)) return 4;
        }
        return -1;
    }

    private static void writeWrapper(MethodVisitor mv, String owner, String original, String desc, int phase) {
        Type[] arguments = Type.getArgumentTypes(desc);
        Type result = Type.getReturnType(desc);
        int timerSlot = 1;
        for (Type argument : arguments) timerSlot += argument.getSize();
        mv.visitCode();
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false);
        mv.visitVarInsn(Opcodes.LSTORE, timerSlot);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        int slot = 1;
        for (Type argument : arguments) {
            mv.visitVarInsn(argument.getOpcode(Opcodes.ILOAD), slot);
            slot += argument.getSize();
        }
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, owner, original, desc, false);
        int resultSlot = timerSlot + 2;
        if (result.getSort() != Type.VOID) mv.visitVarInsn(result.getOpcode(Opcodes.ISTORE), resultSlot);
        mv.visitLdcInsn(phase);
        mv.visitVarInsn(Opcodes.LLOAD, timerSlot);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/legacycore/bootstrap/ChunkProfiler", "record", "(IJ)V", false);
        if (result.getSort() != Type.VOID) mv.visitVarInsn(result.getOpcode(Opcodes.ILOAD), resultSlot);
        mv.visitInsn(result.getOpcode(Opcodes.IRETURN));
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }
}

