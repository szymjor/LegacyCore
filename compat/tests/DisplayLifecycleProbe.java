import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL11;
import dev.legacycore.compat.LegacyAudio;
import org.lwjgl.openal.AL10;

/** Exercise the compatibility facade rather than only the native bindings. */
public final class DisplayLifecycleProbe {
    public static void main(String[] args)throws Exception{
        Display.setTitle("LegacyCore window lifecycle probe");
        for(int i=0;i<3;i++){
            int width=640+i*32,height=480+i*16;
            Display.setDisplayMode(new DisplayMode(width,height));
            Display.create();
            try{
                if(!Display.isCreated()||!Keyboard.isCreated()||!Mouse.isCreated())throw new AssertionError("Input/display not created");
                Display.setVSyncEnabled(false);
                GL11.glClearColor(0.1f,0.2f,0.3f,1f);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                Display.update();
                if(Display.getWidth()<=0||Display.getHeight()<=0||GL11.glGetError()!=GL11.GL_NO_ERROR)throw new AssertionError("Invalid framebuffer");
                Display.setDisplayMode(new DisplayMode(width+32,height+32));
                for(int f=0;f<3;f++)Display.update();
                if(Display.getWidth()<=0||Display.getHeight()<=0)throw new AssertionError("Resize failed");
            }finally{Display.destroy();}
            if(Display.isCreated()||Keyboard.isCreated()||Mouse.isCreated())throw new AssertionError("Input/display leaked");
            Display.destroy();
        }
        for(int i=0;i<3;i++){
            LegacyAudio.create();
            try{
                if(!LegacyAudio.isCreated())throw new AssertionError("Audio context missing");
                int source=AL10.alGenSources();
                AL10.alDeleteSources(source);
                if(AL10.alGetError()!=AL10.AL_NO_ERROR)throw new AssertionError("Audio lifecycle error");
            }finally{LegacyAudio.destroy();}
            if(LegacyAudio.isCreated())throw new AssertionError("Audio context leaked");
            LegacyAudio.destroy();
        }
        System.out.println("PASS: three display/resize/input and OpenAL create/destroy cycles");
    }
}
