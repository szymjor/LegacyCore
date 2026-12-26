package dev.legacycore.bootstrap;
import dev.legacycore.api.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.logging.*;
import java.util.stream.*;

public final class Bootstrap {
    private static final Logger LOG=Logger.getLogger("LegacyCore");
    public static void main(String[] args) throws Exception {
        Path gameDir=Paths.get(".").toAbsolutePath().normalize();
        for(int i=0;i<args.length;i++) {
            if("--gameDir".equals(args[i]) && i+1<args.length) gameDir=Paths.get(args[++i]).toAbsolutePath().normalize();
            else if(args[i].startsWith("--gameDir=")) gameDir=Paths.get(args[i].substring(10)).toAbsolutePath().normalize();
        }
        String main=System.getProperty("legacycore.gameMain","net.minecraft.client.main.Main");
        Path mods=Files.createDirectories(gameDir.resolve("legacycore-mods"));
        List<ModDescriptor> list=discover(mods);
        List<URL> urls=new ArrayList<>();
        for(String element:System.getProperty("java.class.path").split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if(!element.isEmpty()) urls.add(Paths.get(element).toAbsolutePath().normalize().toUri().toURL());
        }
        for(ModDescriptor d:list) urls.add(d.file.toUri().toURL());
        TransformingLoader loader=new TransformingLoader(urls.toArray(new URL[0]));
        SimpleEventBus events=new SimpleEventBus();
        ClientHooks.install(events);
        if (ClientOptimizationOptions.enabled("skipWorldTransitionGc")) loader.register(new WorldTransitionGcTransformer());
        if (ClientOptimizationOptions.enabled("fontWidthCache")) loader.register(new FontWidthTransformer());
        if (Boolean.getBoolean("legacycore.profileChunks")) loader.register(new ChunkProfilingTransformer());
        if (ClientOptimizationOptions.enabled("chunkVisibilityQueue")) loader.register(new ChunkVisibilityTransformer());
        if (ClientOptimizationOptions.enabled("renderFacingCache")) loader.register(new RenderFacingTransformer());
        if (Boolean.getBoolean("legacycore.releaseMapTextures")) loader.register(new MapTextureTransformer());
        if (Boolean.getBoolean("legacycore.guardIntegratedShutdown")) loader.register(new IntegratedShutdownTransformer());
        loader.register(new ClientHooksTransformer());
        Thread.currentThread().setContextClassLoader(loader);
        LOG.info("LegacyCore 0.5.0 | Java "+System.getProperty("java.version")+" | "+list.size()+" mod(s)");
        for(ModDescriptor d:list) {
            final Path dir=gameDir;
            Class<?> type=Class.forName(d.entry,true,loader);
            Mod mod=type.asSubclass(Mod.class).getDeclaredConstructor().newInstance();
            mod.initialize(new ModContext(){
                public String id(){return d.id;}
                public Path gameDirectory(){return dir;}
                public Logger logger(){return Logger.getLogger("LegacyCore."+d.id);}
                public EventBus events(){return events;}
                public void registerTransformer(ClassTransformer t){loader.register(t);}
            });
            LOG.info("Initialized "+d.id+" "+d.version);
        }
        loader.freeze();
        LOG.info("Launching "+main);
        try { Class.forName(main,true,loader).getMethod("main",String[].class).invoke(null,(Object)args); }
        catch(InvocationTargetException e) {
            Throwable cause=e.getCause();
            if(cause instanceof Error) throw (Error)cause;
            if(cause instanceof Exception) throw (Exception)cause;
            throw new RuntimeException(cause);
        }
    }
    static List<ModDescriptor> discover(Path mods) throws IOException {
        Map<String,ModDescriptor> all=new TreeMap<>();
        try(Stream<Path> stream=Files.list(mods)) {
            for(Path path:stream.filter(Files::isRegularFile).filter(p->p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).sorted().collect(Collectors.toList())) {
                ModDescriptor d=ModDescriptor.read(path);
                if(all.putIfAbsent(d.id,d)!=null) throw new IOException("Duplicate mod id: "+d.id);
            }
        }
        List<ModDescriptor> result=new ArrayList<>();
        Set<String> visiting=new HashSet<>(), done=new HashSet<>();
        for(String id:all.keySet()) visit(id,all,visiting,done,result);
        return result;
    }
    private static void visit(String id,Map<String,ModDescriptor> all,Set<String> visiting,Set<String> done,List<ModDescriptor> result) throws IOException {
        if(done.contains(id)) return;
        ModDescriptor d=all.get(id);
        if(d==null) throw new IOException("Missing dependency: "+id);
        if(!visiting.add(id)) throw new IOException("Dependency cycle at "+id);
        for(String dep:d.depends) visit(dep,all,visiting,done,result);
        visiting.remove(id); done.add(id); result.add(d);
    }
}

