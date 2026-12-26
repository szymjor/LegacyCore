package dev.legacycore.bootstrap;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/** Conservative cleanup of registry entries owned by the map renderer, after vanilla GL deletion. */
public final class MapTextureCleanup {
    private static final Logger LOG=Logger.getLogger("LegacyCore.MapTextures");
    private static final String MANAGER_HASH="0b9ed53682eb89ffa841ae4aa66e9e1b2a5071c215d45dfbab796f5e3ade95d4";
    private static final AtomicBoolean REPORTED=new AtomicBoolean();
    private static final ClassValue<Optional<Field>> REGISTRY=new ClassValue<>(){
        @Override protected Optional<Field> computeValue(Class<?> manager){
            if(!manager.getName().equals("bmj"))return Optional.empty();
            try(InputStream input=manager.getResourceAsStream("/bmj.class")){
                if(input==null||!VanillaFingerprint.matches(input.readAllBytes(),MANAGER_HASH))return Optional.empty();
                Field field=manager.getDeclaredField("b");
                if(field.getType()!=Map.class||!field.trySetAccessible())return Optional.empty();
                return Optional.of(field);
            }catch(Exception failure){return Optional.empty();}
        }
    };
    private MapTextureCleanup(){}
    public static void retire(Object manager,Object key){
        if(manager==null||key==null||!key.getClass().getName().equals("jy")||!key.toString().startsWith("minecraft:dynamic/map/"))return;
        try{
            Optional<Field> field=REGISTRY.get(manager.getClass());
            if(field.isEmpty()){if(REPORTED.compareAndSet(false,true))LOG.warning("Map cleanup skipped: unverified texture manager");return;}
            Map<?,?> registry=(Map<?,?>)field.get().get(manager);
            Object value=registry.get(key);
            // Dynamic map textures are vanilla blz objects. Do not remove modded or unrelated textures.
            if(value!=null&&value.getClass().getName().equals("blz"))registry.remove(key,value);
        }catch(RuntimeException|IllegalAccessException failure){if(REPORTED.compareAndSet(false,true))LOG.warning("Map cleanup skipped: "+failure);}
    }
}
