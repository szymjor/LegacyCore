package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import java.util.logging.Logger;
import org.objectweb.asm.*;

/** Guard only the local integrated server's final logout-task wait. */
final class IntegratedShutdownTransformer implements ClassTransformer {
    private static final String HASH="6457699600875b212950be9a440382648cfd447e3a6d35b6e83178125dce42d9";
    private static final Logger LOG=Logger.getLogger("LegacyCore.IntegratedShutdown");
    @Override public byte[] transform(String name,byte[] input){
        if(!name.equals("bpo"))return null;
        if(!VanillaFingerprint.matches(input,HASH)){LOG.warning("Integrated shutdown guard skipped: unknown fingerprint");return null;}
        ClassReader reader=new ClassReader(input);ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
        int[] found={0};
        reader.accept(new ClassVisitor(Opcodes.ASM9,writer){
            @Override public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){
                MethodVisitor mv=super.visitMethod(a,n,d,s,e);
                if(!n.equals("w")||!d.equals("()V"))return mv;
                return new MethodVisitor(Opcodes.ASM9,mv){
                    @Override public void visitMethodInsn(int op,String owner,String method,String desc,boolean itf){
                        if(op==Opcodes.INVOKESTATIC&&owner.equals("com/google/common/util/concurrent/Futures")&&method.equals("getUnchecked")&&desc.equals("(Ljava/util/concurrent/Future;)Ljava/lang/Object;")){
                            found[0]++;
                            super.visitVarInsn(Opcodes.ALOAD,0);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC,"dev/legacycore/bootstrap/IntegratedShutdownGuard","await","(Ljava/util/concurrent/Future;Ljava/lang/Object;)Ljava/util/concurrent/Future;",false);
                        }
                        super.visitMethodInsn(op,owner,method,desc,itf);
                    }
                };
            }
        },0);
        if(found[0]!=1){LOG.warning("Integrated shutdown guard skipped: unexpected call count");return null;}
        LOG.info("Installed integrated-server shutdown guard");return writer.toByteArray();
    }
}
