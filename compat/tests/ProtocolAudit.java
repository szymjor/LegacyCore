package dev.legacycore.bootstrap;

import dev.legacycore.api.ClassTransformer;
import dev.legacycore.compat.CompatibilityAgent;
import org.objectweb.asm.*;
import java.util.*;
import java.util.jar.JarFile;

/** Runs the actual transformers on locally installed vanilla bytes without launching gameplay. */
public final class ProtocolAudit {
    private static final Set<String> CORE_OFF=Set.of("ave");
    private static final Set<String> CORE_ON=Set.of("ave","avn","bhw","bgf");
    private static final Set<String> CORE_PROFILE=Set.of("ave","avn","bhw","bgf","bht","bho");
    private static final Set<String> COMPAT_ALLOWED=Set.of("auz","avc","bfk","bfl","bjl","bqs","paulscode/sound/libraries/ChannelLWJGLOpenAL","paulscode/sound/libraries/LibraryLWJGLOpenAL","paulscode/sound/libraries/SourceLWJGLOpenAL");
    private static final Set<String> STATUS_AND_TRANSPORT=Set.of("bdd","bde","bdg","bdg$1","bdg$2","ek","el","ep","ff","jc","jv","jr","jq","js","js$a","js$c");
    record Invocation(String method,int opcode,String owner,String name,String desc,boolean itf) {}

    private static List<Invocation> calls(byte[] bytes) {
        var result=new ArrayList<Invocation>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9){
            @Override public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e) {
                return new MethodVisitor(Opcodes.ASM9){
                    @Override public void visitMethodInsn(int op,String owner,String name,String descriptor,boolean itf){
                        result.add(new Invocation(n+d,op,owner,name,descriptor,itf));
                    }
                };
            }
        },ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
        return result;
    }
    private static List<Invocation> mapped(List<Invocation> before) {
        return before.stream().map(c->{
            var m=c.opcode()==Opcodes.INVOKESTATIC?CompatibilityAgent.map(c.owner(),c.name(),c.desc()):null;
            return m==null?c:new Invocation(c.method(),c.opcode(),m.owner(),m.name(),m.desc(),false);
        }).toList();
    }
    private static byte[] apply(String name,byte[] original,List<ClassTransformer> transformers) throws Exception {
        byte[] current=original;
        for(var transformer:transformers) {
            var next=transformer.transform(name.replace('/','.'),current);
            if(next!=null)current=next;
        }
        return current;
    }
    public static void main(String[] args) throws Exception {
        var off=List.<ClassTransformer>of(new ClientHooksTransformer());
        var on=List.<ClassTransformer>of(new WorldTransitionGcTransformer(),new FontWidthTransformer(),new ChunkVisibilityTransformer(),new RenderFacingTransformer(),new ClientHooksTransformer());
        var profile=List.<ClassTransformer>of(new WorldTransitionGcTransformer(),new FontWidthTransformer(),new ChunkProfilingTransformer(),new ChunkVisibilityTransformer(),new RenderFacingTransformer(),new ClientHooksTransformer());
        var map=List.<ClassTransformer>of(new MapTextureTransformer(),new ClientHooksTransformer());var changedMap=new TreeSet<String>();
        var shutdown=List.<ClassTransformer>of(new IntegratedShutdownTransformer(),new ClientHooksTransformer());var changedShutdown=new TreeSet<String>();
        var changedOff=new TreeSet<String>();var changedOn=new TreeSet<String>();var changedProfile=new TreeSet<String>();var compat=new TreeSet<String>();var combined=new TreeSet<String>();
        int count=0, protectedCount=0, directNetwork=0;
        for(String file:args)try(var jar=new JarFile(file)){
            for(var entry:Collections.list(jar.entries())){
                if(!entry.getName().endsWith(".class")||entry.getName().startsWith("META-INF/"))continue;
                byte[] original;try(var in=jar.getInputStream(entry)){original=in.readAllBytes();}
                String name=new ClassReader(original).getClassName();
                if(name.equals("avq")){
                    byte[] changed=original.clone();changed[changed.length-1]^=1;
                    if(new MapTextureTransformer().transform(name,changed)!=null)throw new AssertionError("Map cleanup accepted an unrecognized fingerprint");
                }
                if(name.equals("bpo")){
                    byte[] changed=original.clone();changed[changed.length-1]^=1;
                    if(new IntegratedShutdownTransformer().transform(name,changed)!=null)throw new AssertionError("Shutdown guard accepted an unrecognized fingerprint");
                }
                count++;
                var originalCalls=calls(original);
                boolean direct=originalCalls.stream().anyMatch(c->c.owner().startsWith("io/netty/")||c.owner().startsWith("java/net/")||c.owner().startsWith("javax/crypto/")||c.owner().startsWith("com/mojang/authlib/minecraft/"));
                boolean protectedClass=STATUS_AND_TRANSPORT.contains(name)||name.startsWith("io/netty/")||name.startsWith("com/mojang/authlib/");
                if(direct)directNetwork++;
                if(protectedClass)protectedCount++;
                var a=apply(name,original,off);var b=apply(name,original,on);var p=apply(name,original,profile);
                if(!Arrays.equals(original,a))changedOff.add(name);
                if(!Arrays.equals(original,b))changedOn.add(name);
                byte[] m=apply(name,original,map);if(!Arrays.equals(original,m))changedMap.add(name);
                byte[] g=apply(name,original,shutdown);if(!Arrays.equals(original,g))changedShutdown.add(name);
                if(name.equals("bpo")){
                    var expected=new ArrayList<>(originalCalls);
                    var wait=new Invocation("w()V",Opcodes.INVOKESTATIC,"com/google/common/util/concurrent/Futures","getUnchecked","(Ljava/util/concurrent/Future;)Ljava/lang/Object;",false);
                    int at=expected.indexOf(wait);if(at<0)throw new AssertionError("Missing original logout wait");
                    expected.add(at,new Invocation("w()V",Opcodes.INVOKESTATIC,"dev/legacycore/bootstrap/IntegratedShutdownGuard","await","(Ljava/util/concurrent/Future;Ljava/lang/Object;)Ljava/util/concurrent/Future;",false));
                    if(!expected.equals(calls(g)))throw new AssertionError("Unexpected integrated-server call changes");
                }
                if(!Arrays.equals(original,p))changedProfile.add(name);
                byte[] adapted=CompatibilityAgent.target(name)?CompatibilityAgent.rewrite(original):null;
                byte[] adaptedCombined=CompatibilityAgent.target(name)?CompatibilityAgent.rewrite(b):null;
                if(adapted!=null){
                    compat.add(name);
                    if(!mapped(originalCalls).equals(calls(adapted)))throw new AssertionError("Unexpected compatibility call changes in "+name);
                }
                if(adaptedCombined!=null){
                    combined.add(name);
                    if(!mapped(calls(b)).equals(calls(adaptedCombined)))throw new AssertionError("Unexpected combined call changes in "+name);
                }
                if(protectedClass&&(!Arrays.equals(original,a)||!Arrays.equals(original,b)||!Arrays.equals(original,p)||!Arrays.equals(original,m)||!Arrays.equals(original,g)||adapted!=null||adaptedCombined!=null))
                    throw new AssertionError("Protected protocol/auth class changed: "+name);
                if(direct&&adapted!=null)throw new AssertionError("Compatibility adapter touched a direct networking/crypto class: "+name);
            }
        }
        if(!changedOff.equals(CORE_OFF)||!changedOn.equals(CORE_ON)||!changedProfile.equals(CORE_PROFILE))
            throw new AssertionError("Core transformation scope differs: "+changedOff+" / "+changedOn+" / "+changedProfile);
        if(!changedMap.equals(Set.of("ave","avq")))throw new AssertionError("Map cleanup scope differs: "+changedMap);
        if(!changedShutdown.equals(Set.of("ave","bpo")))throw new AssertionError("Shutdown guard scope differs: "+changedShutdown);
        if(!compat.equals(COMPAT_ALLOWED)||!combined.equals(COMPAT_ALLOWED))throw new AssertionError("LWJGL compatibility scope differs: "+compat+" / "+combined);
        System.out.println("Classes audited: "+count+"; protected: "+protectedCount+"; direct network/crypto calls: "+directNetwork);
        System.out.println("Map cleanup only: "+changedMap);
        System.out.println("Integrated shutdown guard only: "+changedShutdown);
        System.out.println("Core fixes OFF: "+changedOff);
        System.out.println("Core fixes ON: "+changedOn);
        System.out.println("Core fixes ON + diagnostics: "+changedProfile);
        System.out.println("LWJGL3 compatibility class count: "+compat.size()+" "+compat);
        System.out.println("LWJGL3 + core fixes compatibility class count: "+combined.size());
        System.out.println("PASS: known protocol/authentication classes unchanged; LWJGL3 mapped invocation parity.");
    }
}


