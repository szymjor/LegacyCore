package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import org.objectweb.asm.*;
import java.util.logging.Logger;

/** Minecraft 1.8.9 client hook mapping, verified against the MCP SRG identifiers. */
final class ClientHooksTransformer implements ClassTransformer {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Hooks");
    private static final String HOOKS = "dev/legacycore/bootstrap/ClientHooks";

    static boolean targets(String name) {
        return "ave".equals(name) || "net.minecraft.client.Minecraft".equals(name);
    }

    @Override public byte[] transform(String name, byte[] input) {
        if (!targets(name)) return null;
        boolean obfuscated = "ave".equals(name);
        ClassReader reader = new ClassReader(input);
        if (!name.replace('.', '/').equals(reader.getClassName())) throw new IllegalArgumentException("Client class name mismatch");
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        final int[] installed = new int[2];
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, method, descriptor, signature, exceptions);
                if (!"()V".equals(descriptor) || (access & (Opcodes.ACC_STATIC | Opcodes.ACC_NATIVE | Opcodes.ACC_ABSTRACT)) != 0) return delegate;
                boolean tick = obfuscated ? "s".equals(method) : "runTick".equals(method) || "func_71407_l".equals(method);
                boolean frame = obfuscated ? "av".equals(method) : "runGameLoop".equals(method) || "func_71411_J".equals(method);
                if (!tick && !frame) return delegate;
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override public void visitCode() {
                        super.visitCode();
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, tick ? "onTickStart" : "onFrameStart", "()V", false);
                        installed[tick ? 0 : 1]++;
                    }
                };
            }
        }, 0);
        if (installed[0] != 1 || installed[1] != 1) throw new IllegalStateException("Unsupported Minecraft client mapping: " + name);
        LOG.info("Installed client tick and frame hooks in " + name);
        return writer.toByteArray();
    }
}
