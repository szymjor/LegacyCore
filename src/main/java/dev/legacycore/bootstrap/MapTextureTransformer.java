package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import java.util.logging.Logger;
import org.objectweb.asm.*;

/** Retire only private map textures after the original renderer deletes their GL names. */
final class MapTextureTransformer implements ClassTransformer {
    private static final String HASH="01e95cfe5d31b2f541a835e5303b4304b6dba02405328b36c3a9030518290e2a";
    private static final Logger LOG=Logger.getLogger("LegacyCore.MapTextures");
    @Override public byte[] transform(String name,byte[] input){
        if(!"avq".equals(name))return null;
        if(!VanillaFingerprint.matches(input,HASH)){LOG.warning("Map cleanup skipped: unverified renderer fingerprint");return null;}
        try{
            ClassReader reader=new ClassReader(input);ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
            int[] found={0};
            reader.accept(new ClassVisitor(Opcodes.ASM9,writer){
                @Override public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){
                    MethodVisitor mv=super.visitMethod(a,n,d,s,e);
                    if(!n.equals("a")||!d.equals("()V"))return mv;
                    return new MethodVisitor(Opcodes.ASM9,mv){
                        @Override public void visitMethodInsn(int op,String owner,String method,String desc,boolean itf){
                            if(op==Opcodes.INVOKEVIRTUAL&&owner.equals("bmj")&&method.equals("c")&&desc.equals("(Ljy;)V")){
                                found[0]++;
                                super.visitInsn(Opcodes.DUP2);
                                super.visitMethodInsn(op,owner,method,desc,itf);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC,"dev/legacycore/bootstrap/MapTextureCleanup","retire","(Ljava/lang/Object;Ljava/lang/Object;)V",false);
                            }else super.visitMethodInsn(op,owner,method,desc,itf);
                        }
                    };
                }
            },0);
            if(found[0]!=1){LOG.warning("Map cleanup skipped: expected exactly one map deletion call");return null;}
            LOG.info("Installed map texture registry cleanup (one world-scoped deletion call)");return writer.toByteArray();
        }catch(RuntimeException failure){LOG.log(java.util.logging.Level.WARNING,"Map cleanup skipped",failure);return null;}
    }
}
