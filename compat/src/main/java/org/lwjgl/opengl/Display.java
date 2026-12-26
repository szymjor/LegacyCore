package org.lwjgl.opengl;

import org.lwjgl.LWJGLException;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.system.MemoryStack;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.concurrent.locks.LockSupport;
import static org.lwjgl.glfw.GLFW.*;

/** Fixed-function compatible desktop context. GLFW events are polled only in update(). */
public final class Display {
    private static long window;
    private static GLDebugMessageCallback debugCallback;
    private static boolean initialized,fullscreen,resizable=true,vsync,resized,focused=true;
    private static String title="LegacyCore";
    private static DisplayMode mode=new DisplayMode(854,480),windowedMode=mode;
    private static int width=854,height=480,windowWidth=854,windowHeight=480,windowX=100,windowY=100;
    private static ByteBuffer[] icons;
    private static long nextFrame;
    private static int syncRate;
    private Display(){}
    private static void init(){if(!initialized){if(!glfwInit())throw new IllegalStateException("GLFW initialization failed");initialized=true;}}
    public static long handle(){return window;}
    public static int getWidth(){return width;} public static int getHeight(){return height;}
    public static int windowWidth(){return Math.max(1,windowWidth);} public static int windowHeight(){return Math.max(1,windowHeight);}
    public static boolean isCreated(){return window!=0;} public static boolean isActive(){return window!=0&&focused;}
    public static boolean isCloseRequested(){return window!=0&&glfwWindowShouldClose(window);}
    public static boolean wasResized(){boolean b=resized;resized=false;return b;}
    public static DisplayMode getDisplayMode(){return mode;}
    private static DisplayMode convert(GLFWVidMode m){return new DisplayMode(m.width(),m.height(),m.redBits()+m.greenBits()+m.blueBits(),m.refreshRate());}
    public static DisplayMode getDesktopDisplayMode(){init();GLFWVidMode m=glfwGetVideoMode(glfwGetPrimaryMonitor());if(m==null)throw new IllegalStateException("No desktop display mode");return convert(m);}
    public static DisplayMode[] getAvailableDisplayModes() throws LWJGLException {init();GLFWVidMode.Buffer modes=glfwGetVideoModes(glfwGetPrimaryMonitor());if(modes==null)throw new LWJGLException("No monitor modes");ArrayList<DisplayMode> result=new ArrayList<>();for(int i=0;i<modes.limit();i++)result.add(convert(modes.get(i)));return result.toArray(DisplayMode[]::new);}
    public static void setDisplayMode(DisplayMode m) throws LWJGLException {mode=m;if(!fullscreen)windowedMode=m;if(window!=0){if(fullscreen)applyFullscreen();else glfwSetWindowSize(window,m.getWidth(),m.getHeight());}else{width=m.getWidth();height=m.getHeight();}}
    public static void setFullscreen(boolean value) throws LWJGLException {if(value==fullscreen)return;if(window!=0&&value){try(MemoryStack s=MemoryStack.stackPush()){IntBuffer x=s.mallocInt(1),y=s.mallocInt(1);glfwGetWindowPos(window,x,y);windowX=x.get(0);windowY=y.get(0);}windowedMode=new DisplayMode(windowWidth,windowHeight);}fullscreen=value;if(window!=0)applyFullscreen();}
    private static void applyFullscreen(){if(fullscreen){glfwSetWindowMonitor(window,glfwGetPrimaryMonitor(),0,0,mode.getWidth(),mode.getHeight(),mode.getFrequency()>0?mode.getFrequency():GLFW_DONT_CARE);}else{glfwSetWindowMonitor(window,0,windowX,windowY,windowedMode.getWidth(),windowedMode.getHeight(),GLFW_DONT_CARE);mode=windowedMode;}glfwSwapInterval(vsync?1:0);}
    public static void setTitle(String value){title=value;if(window!=0)glfwSetWindowTitle(window,value);}
    public static void setResizable(boolean value){resizable=value;if(window!=0)glfwSetWindowAttrib(window,GLFW_RESIZABLE,value?GLFW_TRUE:GLFW_FALSE);}
    public static void setVSyncEnabled(boolean value){vsync=value;if(window!=0)glfwSwapInterval(value?1:0);}
    public static int setIcon(ByteBuffer[] value){icons=value;if(window==0||value==null)return value==null?0:value.length;return applyIcons();}
    private static int applyIcons(){if(icons==null||icons.length==0)return 0;try(GLFWImage.Buffer images=GLFWImage.malloc(icons.length)){int n=0;ByteBuffer[] direct=new ByteBuffer[icons.length];for(ByteBuffer b:icons){if(b==null)continue;int side=(int)Math.sqrt(b.remaining()/4.0);if(side>0&&side*side*4==b.remaining()){ByteBuffer pixels=org.lwjgl.BufferUtils.createByteBuffer(b.remaining());pixels.put(b.duplicate()).flip();direct[n]=pixels;images.get(n++).width(side).height(side).pixels(pixels);}}if(n>0){images.position(0).limit(n);glfwSetWindowIcon(window,images);java.lang.ref.Reference.reachabilityFence(direct);}return n;}}
    public static void create() throws LWJGLException {create(new PixelFormat());}
    public static void create(PixelFormat format) throws LWJGLException {
        if(window!=0)throw new LWJGLException("Display already created");
        init();glfwDefaultWindowHints();glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);glfwWindowHint(GLFW_RESIZABLE,resizable?GLFW_TRUE:GLFW_FALSE);glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,2);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);glfwWindowHint(GLFW_DEPTH_BITS,format.depthBits);
        if(Boolean.getBoolean("legacycore.glDebug"))glfwWindowHint(GLFW_OPENGL_DEBUG_CONTEXT,GLFW_TRUE);
        window=glfwCreateWindow(mode.getWidth(),mode.getHeight(),title,fullscreen?glfwGetPrimaryMonitor():0,0);
        if(window==0)throw new LWJGLException("GLFW compatibility context creation failed");
        try{
            glfwMakeContextCurrent(window);GL.createCapabilities();installDebugCallback();glfwSwapInterval(vsync?1:0);
            try(MemoryStack s=MemoryStack.stackPush()){IntBuffer x=s.mallocInt(1),y=s.mallocInt(1);glfwGetWindowSize(window,x,y);windowWidth=x.get(0);windowHeight=y.get(0);glfwGetFramebufferSize(window,x,y);width=x.get(0);height=y.get(0);}
            glfwSetWindowSizeCallback(window,(w,x,y)->{windowWidth=Math.max(1,x);windowHeight=Math.max(1,y);});
            glfwSetFramebufferSizeCallback(window,(w,x,y)->{if(x>0&&y>0){width=x;height=y;resized=true;}});
            glfwSetWindowFocusCallback(window,(w,f)->{focused=f;if(!f){Keyboard.focusLost();Mouse.focusLost();}});
            Keyboard.attach(window);Mouse.attach(window);applyIcons();glfwShowWindow(window);focused=glfwGetWindowAttrib(window,GLFW_FOCUSED)==GLFW_TRUE;
            System.out.println("LegacyCore LWJGL 3 backend: "+org.lwjgl.Sys.getVersion()+" | "+GL11.glGetString(GL11.GL_RENDERER)+" | GL "+GL11.glGetString(GL11.GL_VERSION));
        }catch(Throwable failure){destroy();throw new LWJGLException("GLFW initialization failed",failure);}
    }
    /** Opt-in diagnostic only: synchronous driver messages with the Java call stack. */
    private static void installDebugCallback(){
        if(!Boolean.getBoolean("legacycore.glDebug"))return;
        if(!GL.getCapabilities().OpenGL43){System.err.println("LegacyCore GL debug unavailable");return;}
        debugCallback=GLDebugMessageCallback.create((source,type,id,severity,length,message,user)->{
            if(type!=GL43.GL_DEBUG_TYPE_ERROR)return;
            System.err.println("LegacyCore GL debug error "+id+": "+GLDebugMessageCallback.getMessage(length,message));
            new IllegalStateException("OpenGL call site (diagnostic)").printStackTrace(System.err);
        });
        GL11.glEnable(GL43.GL_DEBUG_OUTPUT);
        GL11.glEnable(GL43.GL_DEBUG_OUTPUT_SYNCHRONOUS);
        GL43.glDebugMessageCallback(debugCallback,0);
    }
    private static void releaseDebugCallback(){
        if(debugCallback==null)return;
        GL43.glDebugMessageCallback(null,0);
        debugCallback.free();debugCallback=null;
    }
    public static void update(){if(window==0)return;glfwSwapBuffers(window);glfwPollEvents();Keyboard.finishPoll();}
    public static void sync(int fps){
        if(fps<=0){nextFrame=0;syncRate=0;return;}
        long now=System.nanoTime(),period=1_000_000_000L/fps;
        if(nextFrame==0||syncRate!=fps){nextFrame=now+period;syncRate=fps;}
        long target=nextFrame;
        while((now=System.nanoTime())<target){long remaining=target-now;if(remaining>2_000_000L)LockSupport.parkNanos(remaining-900_000L);else if(remaining>200_000L)Thread.yield();else Thread.onSpinWait();}
        // If rendering was late, never add a full extra frame of waiting.
        nextFrame=Math.max(target+period,now);
    }
    public static void destroy(){if(window!=0){Keyboard.detach();Mouse.detach();Callbacks.glfwFreeCallbacks(window);releaseDebugCallback();GL.setCapabilities(null);GLContext.clear();glfwDestroyWindow(window);window=0;}if(initialized){glfwTerminate();initialized=false;}}
}




