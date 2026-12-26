import java.io.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;

/** Static binary-linkage screen. Reflection, native ABI, configuration and behavior are not tested here. */
public final class DependencyAudit {
    record Ref(String owner,String name,String desc,boolean method,boolean isStatic) {}
    record Member(String name,String desc,boolean method,boolean isStatic) {}
    record Info(String parent,List<String> interfaces,Set<Member> members) {}
    static final Map<String,Info> api=new HashMap<>();
    static final Map<Ref,String> refs=new LinkedHashMap<>();
    static final Set<String> types=new TreeSet<>();
    static String prefix;
    static boolean relevant(String s){return s!=null&&s.startsWith(prefix);}
    static void type(String t){
        if(t==null)return;
        if(t.startsWith("[")){desc(t);return;}
        if(relevant(t))types.add(t);
    }
    static void desc(String d){
        if(d==null)return;
        int i=0;
        while((i=d.indexOf('L',i))>=0){
            int end=d.indexOf(';',i);if(end<0)break;
            type(d.substring(i+1,end));i=end+1;
        }
    }
    static void reference(String caller,String owner,String name,String d,boolean method,boolean isStatic){
        type(owner);desc(d);
        if(relevant(owner))refs.putIfAbsent(new Ref(owner,name,d,method,isStatic),caller);
    }
    static void read(String path,boolean catalog)throws IOException{
        try(JarFile jar=new JarFile(path)){
            for(JarEntry e:Collections.list(jar.entries())){
                if(!e.getName().endsWith(".class")||e.getName().startsWith("META-INF/")||e.getName().equals("module-info.class"))continue;
                try(InputStream in=jar.getInputStream(e)){
                    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9){
                        String caller;
                        Set<Member> members=new HashSet<>();
                        @Override public void visit(int v,int access,String n,String sig,String p,String[] i){
                            caller=n;
                            if(catalog)DependencyAudit.api.putIfAbsent(n,new Info(p,Arrays.asList(i),members));
                            else {type(p);for(String t:i)type(t);}
                        }
                        boolean exposed(int access){return (access&(Opcodes.ACC_PUBLIC|Opcodes.ACC_PROTECTED))!=0;}
                        @Override public FieldVisitor visitField(int access,String name,String d,String sig,Object v){
                            if(catalog){if(exposed(access))members.add(new Member(name,d,false,(access&Opcodes.ACC_STATIC)!=0));}
                            else desc(d);
                            return null;
                        }
                        @Override public MethodVisitor visitMethod(int access,String name,String d,String sig,String[] ex){
                            if(catalog){if(exposed(access))members.add(new Member(name,d,true,(access&Opcodes.ACC_STATIC)!=0));return null;}
                            desc(d);if(ex!=null)for(String t:ex)type(t);
                            return new MethodVisitor(Opcodes.ASM9){
                                @Override public void visitMethodInsn(int o,String owner,String name,String d,boolean i){reference(caller,owner,name,d,true,o==Opcodes.INVOKESTATIC);}
                                @Override public void visitFieldInsn(int o,String owner,String name,String d){reference(caller,owner,name,d,false,o==Opcodes.GETSTATIC||o==Opcodes.PUTSTATIC);}
                                @Override public void visitTypeInsn(int o,String t){type(t);}
                                @Override public void visitTryCatchBlock(Label a,Label b,Label c,String t){type(t);}
                                @Override public void visitMultiANewArrayInsn(String d,int dims){desc(d);}
                                @Override public void visitLdcInsn(Object value){if(value instanceof Type t)desc(t.getDescriptor());}
                            };
                        }
                    },catalog?ClassReader.SKIP_CODE:ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
                }
            }
        }
    }
    static boolean exists(Ref ref,String owner,Set<String> seen){
        if(owner==null||!seen.add(owner))return false;
        Info i=api.get(owner);
        if(i==null){
            if(owner.startsWith("java/"))try{
                Class<?> c=Class.forName(owner.replace('/','.'),false,DependencyAudit.class.getClassLoader());
                if(ref.method){for(var m:c.getMethods())if(m.getName().equals(ref.name)&&Type.getMethodDescriptor(m).equals(ref.desc)&&java.lang.reflect.Modifier.isStatic(m.getModifiers())==ref.isStatic)return true;}
                else for(var f:c.getFields())if(f.getName().equals(ref.name)&&Type.getDescriptor(f.getType()).equals(ref.desc)&&java.lang.reflect.Modifier.isStatic(f.getModifiers())==ref.isStatic)return true;
            }catch(Throwable ignored){}
            return false;
        }
        if(i.members.contains(new Member(ref.name,ref.desc,ref.method,ref.isStatic)))return true;
        if(ref.name.equals("<init>"))return false;
        if(exists(ref,i.parent,seen))return true;
        for(String p:i.interfaces)if(exists(ref,p,seen))return true;
        return false;
    }
    public static void main(String[] args)throws Exception{
        prefix=args[0];boolean catalog=true;
        for(int i=1;i<args.length;i++){if(args[i].equals("--")){catalog=false;continue;}read(args[i],catalog);}
        int missing=0;
        for(String t:types)if(!api.containsKey(t)){System.out.println("MISSING CLASS "+t);missing++;}
        for(var e:refs.entrySet())if(!exists(e.getKey(),e.getKey().owner,new HashSet<>())){
            System.out.println("MISSING MEMBER "+e.getKey()+" from "+e.getValue());missing++;
        }
        System.out.println("PREFIX "+prefix+" TYPES "+types.size()+" MEMBERS "+refs.size()+" MISSING "+missing);
    }
}

