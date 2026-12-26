package org.lwjgl.input;

import java.util.Arrays;
import org.lwjgl.opengl.Display;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.glfw.GLFW.*;

/** GLFW callback events, in the same display-update cycle as the legacy API. */
public final class Mouse {
    private static final int CAPACITY=256;
    private static final int[] buttons=new int[CAPACITY],xs=new int[CAPACITY],ys=new int[CAPACITY],wheels=new int[CAPACITY];
    private static final boolean[] downs=new boolean[CAPACITY];
    private static int head,size,eventButton=-1,eventX,eventY,eventWheel;
    private static boolean eventDown;
    private static final boolean[] pressed=new boolean[GLFW_MOUSE_BUTTON_LAST+1];
    private static long window;
    private static boolean grabbed,inside,known;
    private static double lastX,lastY,dx,dy,wheel;
    private static int x,y;
    public static void attach(long w){window=w;head=size=0;Arrays.fill(pressed,false);known=false;dx=dy=wheel=0;grabbed=false;inside=glfwGetWindowAttrib(w,GLFW_HOVERED)==GLFW_TRUE;
        glfwSetCursorPosCallback(w,(win,a,b)->move(a,b));glfwSetMouseButtonCallback(w,(win,b,action,m)->{pressed[b]=action==GLFW_PRESS;enqueue(b,pressed[b],x,y,0);});
        glfwSetScrollCallback(w,(win,a,b)->{int steps=(int)Math.round(b*120);wheel+=steps;enqueue(-1,false,x,y,steps);});glfwSetCursorEnterCallback(w,(win,entered)->inside=entered);
        readPosition();}
    private static void readPosition(){if(window==0)return;try(MemoryStack s=MemoryStack.stackPush()){var a=s.mallocDouble(1);var b=s.mallocDouble(1);glfwGetCursorPos(window,a,b);updatePosition(a.get(0),b.get(0));known=true;}}
    private static void updatePosition(double a,double b){lastX=a;lastY=b;x=(int)(a*Display.getWidth()/Display.windowWidth());y=Display.getHeight()-1-(int)(b*Display.getHeight()/Display.windowHeight());if(grabbed){x=Math.clamp(x,0,Math.max(0,Display.getWidth()-1));y=Math.clamp(y,0,Math.max(0,Display.getHeight()-1));}}
    private static void move(double a,double b){if(known){dx+=(a-lastX)*Display.getWidth()/Display.windowWidth();dy+=(lastY-b)*Display.getHeight()/Display.windowHeight();}updatePosition(a,b);known=true;enqueue(-1,false,x,y,0);}
    private static void enqueue(int button,boolean down,int x,int y,int scroll){if(size==CAPACITY){head=(head+1)%CAPACITY;size--;}int tail=(head+size)%CAPACITY;buttons[tail]=button;downs[tail]=down;xs[tail]=x;ys[tail]=y;wheels[tail]=scroll;size++;}
    public static void focusLost(){for(int i=0;i<pressed.length;i++)if(pressed[i]){pressed[i]=false;enqueue(i,false,x,y,0);}dx=dy=0;known=false;}
    public static void detach(){focusLost();head=size=0;window=0;grabbed=false;}
    public static boolean isCreated(){return window!=0;} public static boolean isInsideWindow(){return inside;}
    public static boolean isButtonDown(int b){return b>=0&&b<pressed.length&&pressed[b];}
    public static boolean next(){if(size==0)return false;eventButton=buttons[head];eventDown=downs[head];eventX=xs[head];eventY=ys[head];eventWheel=wheels[head];head=(head+1)%CAPACITY;size--;return true;}
    public static int getEventButton(){return eventButton;} public static boolean getEventButtonState(){return eventDown;} public static int getEventX(){return eventX;} public static int getEventY(){return eventY;}public static int getEventDWheel(){return eventWheel;}
    public static int getX(){return x;}public static int getY(){return y;}
    public static int getDX(){int value=(int)dx;dx-=value;return value;}public static int getDY(){int value=(int)dy;dy-=value;return value;}public static int getDWheel(){int value=(int)wheel;wheel-=value;return value;}
    public static void setCursorPosition(int a,int b){if(window==0)return;double gx=(double)a*Display.windowWidth()/Math.max(1,Display.getWidth());double gy=(double)(Display.getHeight()-1-b)*Display.windowHeight()/Math.max(1,Display.getHeight());updatePosition(gx,gy);glfwSetCursorPos(window,gx,gy);}
    public static void setGrabbed(boolean value){if(window==0||grabbed==value)return;grabbed=value;known=false;dx=dy=0;glfwSetInputMode(window,GLFW_CURSOR,value?GLFW_CURSOR_DISABLED:GLFW_CURSOR_NORMAL);readPosition();}
}

