package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.util.Arrays;
import java.util.logging.Logger;

/** Replaces only the verified client visibility flood-fill queue, keeping its traversal intact. */
final class ChunkVisibilityTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Visibility");
    private static final String HASH = "b77cf9438d91aa5f17a03d4041b67c7cd441a591487a1bd3b30667316d4e7c55";
    private static final String QUEUE = "dev/legacycore/bootstrap/ChunkFloodQueue";
    private static final String FACES = "legacycore$visibilityFaces";

    @Override public byte[] transform(String name, byte[] input) {
        if (!"bhw".equals(name)) return null;
        if (!VanillaFingerprint.matches(input, HASH)) {
            LOG.warning("Visibility optimization skipped: unverified client fingerprint");
            return null;
        }
        try {
            ClassReader reader = new ClassReader(input);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final int[] changes = new int[10];
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String method, String desc,
                        String sig, String[] ex) {
                    MethodVisitor mv = super.visitMethod(access, method, desc, sig, ex);
                    if ("<clinit>".equals(method) && "()V".equals(desc)) {
                        return new MethodVisitor(Opcodes.ASM9, mv) {
                            @Override public void visitInsn(int op) {
                                if (op == Opcodes.RETURN) {
                                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "cq", "values", "()[Lcq;", false);
                                    super.visitFieldInsn(Opcodes.PUTSTATIC, "bhw", FACES, "[Lcq;");
                                    changes[9]++;
                                }
                                super.visitInsn(op);
                            }
                        };
                    }
                    if (!"a".equals(method) || !"(I)Ljava/util/Set;".equals(desc)) return mv;
                    changes[0]++;
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override public void visitFrame(int type, int n, Object[] local, int ns, Object[] stack) {
                            Object[] copy = Arrays.copyOf(local, n);
                            if (n > 3 && ("java/util/Queue".equals(copy[3]) ||
                                    "java/util/LinkedList".equals(copy[3]))) copy[3] = QUEUE;
                            super.visitFrame(type, n, copy, ns, stack);
                        }
                        @Override public void visitTypeInsn(int op, String type) {
                            if (op == Opcodes.CHECKCAST && "java/lang/Integer".equals(type)) {
                                changes[6]++;
                                return;
                            }
                            super.visitTypeInsn(op, type);
                        }
                        @Override public void visitMethodInsn(int op, String owner, String method,
                                String desc, boolean itf) {
                            if (op == Opcodes.INVOKESTATIC && "com/google/common/collect/Lists".equals(owner)
                                    && "newLinkedList".equals(method) && "()Ljava/util/LinkedList;".equals(desc)) {
                                changes[1]++;
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, QUEUE, "create", "()L" + QUEUE + ";", false);
                            } else if (op == Opcodes.INVOKESTATIC && "nl".equals(owner)
                                    && "a".equals(method) && "(I)Ljava/lang/Integer;".equals(desc)) {
                                changes[2]++; // eliminate boxing
                            } else if (op == Opcodes.INVOKEINTERFACE && "java/util/Queue".equals(owner)) {
                                if ("add".equals(method) && "(Ljava/lang/Object;)Z".equals(desc)) {
                                    changes[3]++;
                                    super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, QUEUE, "add", "(I)Z", false);
                                } else if ("isEmpty".equals(method) && "()Z".equals(desc)) {
                                    changes[4]++;
                                    super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, QUEUE, method, desc, false);
                                } else if ("poll".equals(method) && "()Ljava/lang/Object;".equals(desc)) {
                                    changes[5]++;
                                    super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, QUEUE, method, "()I", false);
                                } else throw new IllegalStateException("Unexpected queue operation");
                            } else if (op == Opcodes.INVOKEVIRTUAL && "java/lang/Integer".equals(owner)
                                    && "intValue".equals(method) && "()I".equals(desc)) {
                                changes[7]++; // primitive result already on stack
                            } else if (op == Opcodes.INVOKESTATIC && "cq".equals(owner)
                                    && "values".equals(method) && "()[Lcq;".equals(desc)) {
                                changes[8]++;
                                super.visitFieldInsn(Opcodes.GETSTATIC, "bhw", FACES, "[Lcq;");
                            } else super.visitMethodInsn(op, owner, method, desc, itf);
                        }
                    };
                }
                @Override public void visitEnd() {
                    super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL |
                        Opcodes.ACC_SYNTHETIC, FACES, "[Lcq;", null, null).visitEnd();
                    super.visitEnd();
                }
            }, ClassReader.EXPAND_FRAMES);
            if (!Arrays.equals(changes, new int[]{1,1,2,2,1,1,1,1,1,1})) {
                LOG.warning("Visibility optimization skipped: unexpected instruction counts");
                return null;
            }
            byte[] result = writer.toByteArray();
            LOG.info("Installed primitive client visibility queue and read-only facing snapshot");
            return result;
        } catch (RuntimeException failure) {
            LOG.log(java.util.logging.Level.WARNING, "Visibility optimization skipped", failure);
            return null;
        }
    }
}
