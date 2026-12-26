package dev.legacycore.compat;
import org.lwjgl.LWJGLException;
import org.lwjgl.openal.*;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
/** Owns exactly the device/context formerly managed by LWJGL 2 AL. */
public final class LegacyAudio {
    private static long device,context;
    public static synchronized boolean isCreated(){return context!=0;}
    public static synchronized void create() throws LWJGLException {
        if(context!=0)return;
        device=ALC10.alcOpenDevice((ByteBuffer)null);
        if(device==0)throw new LWJGLException("OpenAL device unavailable");
        try{
            ALCCapabilities cap=ALC.createCapabilities(device);
            context=ALC10.alcCreateContext(device,(IntBuffer)null);
            if(context==0||!ALC10.alcMakeContextCurrent(context))throw new LWJGLException("OpenAL context unavailable");
            AL.setCurrentProcess(AL.createCapabilities(cap));
        }catch(Exception e){destroy();if(e instanceof LWJGLException le)throw le;throw new LWJGLException("OpenAL initialization failed",e);}
    }
    public static synchronized void destroy(){
        if(context!=0){ALC10.alcMakeContextCurrent(0);ALC10.alcDestroyContext(context);context=0;}
        AL.setCurrentProcess(null);
        if(device!=0){ALC10.alcCloseDevice(device);device=0;}
    }
}
