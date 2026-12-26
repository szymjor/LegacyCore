package dev.legacycore.compat;

import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.Map;
import org.objectweb.asm.*;

/** Adapts only client/dependency API call sites after LegacyCore's fingerprint-gated agent. */
public final class CompatibilityAgent {
    private static final String GL11="org/lwjgl/opengl/GL11", GL20="org/lwjgl/opengl/GL20", ARB="org/lwjgl/opengl/ARBShaderObjects";
    private static final String AL="org/lwjgl/openal/AL", AL10="org/lwjgl/openal/AL10";
    private static final String AUDIO="dev/legacycore/compat/LegacyAudio", SHADER="dev/legacycore/compat/ShaderSource";
    private static final Map<String,String> GL11_NAMES=Map.of("glFog","glFogfv","glGetFloat","glGetFloatv","glGetInteger","glGetIntegerv","glLight","glLightfv","glLightModel","glLightModelfv","glMultMatrix","glMultMatrixf","glTexEnv","glTexEnvfv","glTexGen","glTexGenfv");
    public record Call(String owner,String name,String desc){}
    public static Call map(String owner,String name,String desc){
        if(owner.equals(GL11)&&GL11_NAMES.containsKey(name)&&desc.contains("Buffer;"))return new Call(owner,GL11_NAMES.get(name),desc);
        if(owner.equals(GL20)||owner.equals(ARB)){
            String suffix=owner.equals(ARB)?"ARB":"";
            if(name.equals("glShaderSource"+suffix)&&desc.equals("(ILjava/nio/ByteBuffer;)V"))return new Call(SHADER,name,desc);
            String n=suffix.isEmpty()?name:name.substring(0,name.endsWith(suffix)?name.length()-suffix.length():name.length());
            if(n.matches("glUniform[1-4]")&&desc.matches("\\(ILjava/nio/(Float|Int)Buffer;\\)V"))return new Call(owner,n+(desc.contains("FloatBuffer")?"fv":"iv")+suffix,desc);
            if(n.matches("glUniformMatrix[234]")&&desc.equals("(IZLjava/nio/FloatBuffer;)V"))return new Call(owner,n+"fv"+suffix,desc);
        }
        if(owner.equals(AL)&&((name.equals("create")||name.equals("destroy"))&&desc.equals("()V")||name.equals("isCreated")&&desc.equals("()Z")))return new Call(AUDIO,name,desc);
        if(owner.equals(AL10)){if(name.equals("alListener")&&desc.equals("(ILjava/nio/FloatBuffer;)V"))return new Call(owner,"alListenerfv",desc);if(name.equals("alSource")&&desc.equals("(IILjava/nio/FloatBuffer;)V"))return new Call(owner,"alSourcefv",desc);if(name.equals("alSourceStop")&&desc.equals("(Ljava/nio/IntBuffer;)V"))return new Call(owner,"alSourceStopv",desc);}
        return null;
    }
    public static boolean target(String name){return name!=null&&(name.indexOf('/')<0||name.startsWith("net/minecraft/")||name.startsWith("com/mojang/realmsclient/")||name.startsWith("paulscode/")||name.startsWith("tv/twitch/"));}
    public static byte[] rewrite(byte[] input){ClassReader r=new ClassReader(input);ClassWriter w=new ClassWriter(r,0);boolean[] changed={false};r.accept(new ClassVisitor(Opcodes.ASM9,w){
        @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] exceptions){return new MethodVisitor(Opcodes.ASM9,super.visitMethod(access,name,desc,sig,exceptions)){
            @Override public void visitMethodInsn(int opcode,String owner,String name,String descriptor,boolean itf){Call c=opcode==Opcodes.INVOKESTATIC?map(owner,name,descriptor):null;if(c!=null){changed[0]=true;super.visitMethodInsn(opcode,c.owner,c.name,c.desc,false);}else super.visitMethodInsn(opcode,owner,name,descriptor,itf);}
        };}
    },0);return changed[0]?w.toByteArray():null;}
    public static void premain(String args,Instrumentation inst){
        inst.addTransformer(new ClassFileTransformer(){@Override public byte[] transform(ClassLoader loader,String name,Class<?> old,ProtectionDomain domain,byte[] input){if(loader!=ClassLoader.getSystemClassLoader()||old!=null||!target(name))return null;try{return rewrite(input);}catch(Throwable error){System.err.println("LegacyCore LWJGL 3 compatibility transform failed: "+name);error.printStackTrace();return new byte[0];}}},false);
        System.out.println("LegacyCore LWJGL 3 compatibility agent ready (client API only)");
    }
}
