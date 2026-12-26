package dev.legacycore.bootstrap;

import dev.legacycore.api.*;
import java.lang.instrument.*;
import java.nio.file.*;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.jar.JarFile;
import java.util.logging.Logger;

/** Independent startup path for launchers that accept custom JVM arguments. */
public final class ModrinthAgent {
    private static final Logger LOG=Logger.getLogger("LegacyCore");
    // The JVM may read these JARs until shutdown.
    private static final List<JarFile> OPEN_JARS=new ArrayList<>();

    public static void premain(String option, Instrumentation instrumentation) throws Exception {
        Path dir=Paths.get(option==null || option.isEmpty() ? System.getProperty("user.dir") : option)
            .toAbsolutePath().normalize();
        if (!Files.isDirectory(dir)) throw new IllegalArgumentException("Invalid instance directory: "+dir);
        Path mods=Files.createDirectories(dir.resolve("legacycore-mods"));
        List<ModDescriptor> descriptors=Bootstrap.discover(mods);
        final List<ClassTransformer> transformers=new java.util.concurrent.CopyOnWriteArrayList<>();
        final SimpleEventBus events=new SimpleEventBus();
        ClientHooks.install(events);
        if (ClientOptimizationOptions.enabled("skipWorldTransitionGc")) transformers.add(new WorldTransitionGcTransformer());
        if (ClientOptimizationOptions.enabled("fontWidthCache")) transformers.add(new FontWidthTransformer());
        if (Boolean.getBoolean("legacycore.profileChunks")) transformers.add(new ChunkProfilingTransformer());
        if (ClientOptimizationOptions.enabled("chunkVisibilityQueue")) transformers.add(new ChunkVisibilityTransformer());
        if (ClientOptimizationOptions.enabled("renderFacingCache")) transformers.add(new RenderFacingTransformer());
        if (Boolean.getBoolean("legacycore.releaseMapTextures")) transformers.add(new MapTextureTransformer());
        if (Boolean.getBoolean("legacycore.guardIntegratedShutdown")) transformers.add(new IntegratedShutdownTransformer());
        transformers.add(new ClientHooksTransformer());
        final java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader loader, String name, Class<?> previous,
                    ProtectionDomain domain, byte[] input) {
                if (name==null || loader!=ClassLoader.getSystemClassLoader()
                    || previous!=null || !(name.startsWith("net/minecraft/") || name.indexOf('/')==-1)) return null;
                if (!ready.get()) {
                    LOG.severe("Game classes must not load during mod initialization: "+name);
                    return new byte[0]; // fail class definition rather than silently skip startup patches
                }
                try {
                    byte[] data=input;
                    boolean changed=false;
                    for (ClassTransformer t:transformers) {
                        byte[] result=t.transform(name.replace('/','.'),data);
                        if(result!=null) {data=result;changed=true;}
                    }
                    return changed?data:null;
                } catch(Throwable failure) {
                    LOG.log(java.util.logging.Level.SEVERE,"Transform failed: "+name,failure);
                    // The JVM ignores transformer exceptions; explicitly reject corrupted classes.
                    return new byte[0];
                }
            }
        },false);
        for(ModDescriptor d:descriptors) {
            JarFile jar=new JarFile(d.file.toFile());
            OPEN_JARS.add(jar);
            instrumentation.appendToSystemClassLoaderSearch(jar);
        }
        for(ModDescriptor d:descriptors) {
            Class<?> type=Class.forName(d.entry,true,ClassLoader.getSystemClassLoader());
            if(!Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath().equals(d.file.toRealPath()))
                throw new IllegalStateException("Mod entrypoint collision: "+d.id);
            Mod mod=type.asSubclass(Mod.class).getDeclaredConstructor().newInstance();
            mod.initialize(new ModContext(){
                public String id(){return d.id;}
                public Path gameDirectory(){return dir;}
                public Logger logger(){return Logger.getLogger("LegacyCore."+d.id);}
                public EventBus events(){return events;}
                public void registerTransformer(ClassTransformer t){
                    if(ready.get()) throw new IllegalStateException("Registration already closed");
                    transformers.add(Objects.requireNonNull(t));
                }
            });
            LOG.info("Initialized "+d.id+" "+d.version);
        }
        ready.set(true);
        LOG.info("LegacyCore 0.5.0 AGENT READY | Java "+System.getProperty("java.version")+" | "+descriptors.size()+" mod(s)");
    }
}

