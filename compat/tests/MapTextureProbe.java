package dev.legacycore.test;

import java.lang.reflect.*;
import java.util.*;
import dev.legacycore.api.*;

import org.lwjgl.opengl.GL11;

/** Real vanilla texture objects on an isolated OpenGL context; no worlds or server connections. */
public final class MapTextureProbe implements Mod {
    private static void require(boolean c,String message){if(!c)throw new AssertionError(message);}
    private boolean done;
    @Override public void initialize(ModContext ctx){ctx.events().subscribe(FrameEvent.class,event->{
        if(done)return;
        try{
            Class<?> clientType=Class.forName("ave");Object client=clientType.getMethod("A").invoke(null);
            if(client==null||clientType.getField("f").get(client)==null)return;
            done=true;
            run(Boolean.getBoolean("legacycore.releaseMapTextures"));
            ctx.logger().info("PASS: map texture lifecycle, recreation, unrelated texture and GPU deletion");
        }catch(Throwable failure){done=true;throw new IllegalStateException("Map texture probe failed",failure);}
    });}
    private static void run(boolean fixed)throws Exception {
        int originalBinding=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            Class<?> managerType=Class.forName("bmj"), location=Class.forName("jy"), tex=Class.forName("blz");
            Object manager=managerType.getConstructor(Class.forName("bni")).newInstance(new Object[]{null});
            Class<?> rendererType=Class.forName("avq"), mapType=Class.forName("atg");
            Object renderer=rendererType.getConstructor(managerType).newInstance(manager);
            Method renderUpdate=rendererType.getMethod("a",mapType), clear=rendererType.getMethod("a");
            Method register=managerType.getMethod("a",String.class,tex), pixels=tex.getMethod("e"), id=tex.getMethod("b");
            Field registryField=managerType.getDeclaredField("b");registryField.setAccessible(true);
            Field mapsField=rendererType.getDeclaredField("c");mapsField.setAccessible(true);
            Map<?,?> registry=(Map<?,?>)registryField.get(manager), maps=(Map<?,?>)mapsField.get(renderer);
            Object unrelated=tex.getConstructor(int.class,int.class).newInstance(16,16);
            Object unrelatedKey=register.invoke(manager,"legacycore_probe_unrelated",unrelated);
            int unrelatedId=(Integer)id.invoke(unrelated);
            int cycleSize=64,cycles=3;int initialSize=registry.size();
            for(int cycle=0;cycle<cycles;cycle++){
                for(int n=0;n<cycleSize;n++) renderUpdate.invoke(renderer,mapType.getConstructor(String.class).newInstance("map_"+n));
                require(maps.size()==cycleSize,"Map cache incorrectly populated");
                int expectedBefore=initialSize+(fixed?cycleSize:(cycle+1)*cycleSize);
                require(registry.size()==expectedBefore,"Unexpected registry count before cleanup: "+registry.size());
                List<Integer> ids=new ArrayList<>();
                for(Object instance:maps.values()){
                    Field texture=instance.getClass().getDeclaredField("c");texture.setAccessible(true);
                    int textureId=(Integer)id.invoke(texture.get(instance));
                    if(GL11.glIsTexture(textureId))ids.add(textureId);
                }
                require(ids.size()==cycleSize,"Expected live map textures: "+ids.size());
                clear.invoke(renderer);
                require(maps.isEmpty(),"Renderer cache not cleared");
                for(int textureId:ids)require(!GL11.glIsTexture(textureId),"Retired texture still allocated: "+textureId);
                require(registry.get(unrelatedKey)==unrelated&&GL11.glIsTexture(unrelatedId),"Unrelated texture affected");
                int retained=0; long pixelBytes=0;
                for(var entry:registry.entrySet())if(entry.getKey().toString().contains("dynamic/map/")){
                    retained++;pixelBytes+=(long)((int[])pixels.invoke(entry.getValue())).length*Integer.BYTES;
                }
                require(retained==(fixed?0:(cycle+1)*cycleSize),"Unexpected retained entries: "+retained);
                require(registry.size()==initialSize+retained,"Unexpected retained non-map entries");
                require(GL11.glGetError()==GL11.GL_NO_ERROR,"GL error during map cleanup");
                System.out.printf("CYCLE %d retired-map-entries=%d retained-pixel-bytes=%d%n",cycle+1,retained,pixelBytes);
            }
            // Recreate a previously used map after cleanup; visual data must still upload and bind.
            Object map=mapType.getConstructor(String.class).newInstance("map_0");renderUpdate.invoke(renderer,map);
            require(maps.size()==1,"Map was not recreated");clear.invoke(renderer);
            require(GL11.glGetError()==GL11.GL_NO_ERROR,"GL error on map recreation");
            // Release the unrelated test texture as well; the test uses its own registry. 
            managerType.getMethod("c",location).invoke(manager,unrelatedKey);
        }finally{Method restore=Class.forName("bml").getDeclaredMethod("b",int.class);restore.setAccessible(true);restore.invoke(null,originalBinding);}
    }
}
