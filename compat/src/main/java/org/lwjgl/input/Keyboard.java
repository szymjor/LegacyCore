package org.lwjgl.input;

import java.util.ArrayDeque;
import java.util.Arrays;
import static org.lwjgl.glfw.GLFW.*;

/** Maps physical GLFW key codes to the legacy key codes kept in options.txt. */
public final class Keyboard {
    private record Event(int key,char character,boolean down,boolean repeat){}
    private static final ArrayDeque<Event> queue=new ArrayDeque<>();
    private static final int[] keys=new int[GLFW_KEY_LAST+1];
    private static final String[] names=new String[256];
    private static final boolean[] pressed=new boolean[256];
    private static long window;
    private static boolean repeatEnabled,discardRepeatChar;
    private static Event current=new Event(0,'\0',false,false),pending;
    static {
        Arrays.fill(names,"NONE");
        map(GLFW_KEY_ESCAPE,1,"ESCAPE");for(int i=0;i<9;i++)map(GLFW_KEY_1+i,2+i,Integer.toString(i+1));map(GLFW_KEY_0,11,"0");
        map(GLFW_KEY_MINUS,12,"MINUS");map(GLFW_KEY_EQUAL,13,"EQUALS");map(GLFW_KEY_BACKSPACE,14,"BACK");map(GLFW_KEY_TAB,15,"TAB");
        row("QWERTYUIOP",16);map(GLFW_KEY_LEFT_BRACKET,26,"LBRACKET");map(GLFW_KEY_RIGHT_BRACKET,27,"RBRACKET");map(GLFW_KEY_ENTER,28,"RETURN");map(GLFW_KEY_LEFT_CONTROL,29,"LCONTROL");
        row("ASDFGHJKL",30);map(GLFW_KEY_SEMICOLON,39,"SEMICOLON");map(GLFW_KEY_APOSTROPHE,40,"APOSTROPHE");map(GLFW_KEY_GRAVE_ACCENT,41,"GRAVE");map(GLFW_KEY_LEFT_SHIFT,42,"LSHIFT");map(GLFW_KEY_BACKSLASH,43,"BACKSLASH");row("ZXCVBNM",44);map(GLFW_KEY_COMMA,51,"COMMA");map(GLFW_KEY_PERIOD,52,"PERIOD");map(GLFW_KEY_SLASH,53,"SLASH");map(GLFW_KEY_RIGHT_SHIFT,54,"RSHIFT");map(GLFW_KEY_KP_MULTIPLY,55,"MULTIPLY");map(GLFW_KEY_LEFT_ALT,56,"LMENU");map(GLFW_KEY_SPACE,57,"SPACE");map(GLFW_KEY_CAPS_LOCK,58,"CAPITAL");for(int i=0;i<10;i++)map(GLFW_KEY_F1+i,59+i,"F"+(i+1));map(GLFW_KEY_NUM_LOCK,69,"NUMLOCK");map(GLFW_KEY_SCROLL_LOCK,70,"SCROLL");
        map(GLFW_KEY_KP_7,71,"NUMPAD7");map(GLFW_KEY_KP_8,72,"NUMPAD8");map(GLFW_KEY_KP_9,73,"NUMPAD9");map(GLFW_KEY_KP_SUBTRACT,74,"SUBTRACT");map(GLFW_KEY_KP_4,75,"NUMPAD4");map(GLFW_KEY_KP_5,76,"NUMPAD5");map(GLFW_KEY_KP_6,77,"NUMPAD6");map(GLFW_KEY_KP_ADD,78,"ADD");map(GLFW_KEY_KP_1,79,"NUMPAD1");map(GLFW_KEY_KP_2,80,"NUMPAD2");map(GLFW_KEY_KP_3,81,"NUMPAD3");map(GLFW_KEY_KP_0,82,"NUMPAD0");map(GLFW_KEY_KP_DECIMAL,83,"DECIMAL");map(GLFW_KEY_F11,87,"F11");map(GLFW_KEY_F12,88,"F12");map(GLFW_KEY_F13,100,"F13");map(GLFW_KEY_F14,101,"F14");map(GLFW_KEY_F15,102,"F15");
        map(GLFW_KEY_KP_ENTER,156,"NUMPADENTER");map(GLFW_KEY_RIGHT_CONTROL,157,"RCONTROL");map(GLFW_KEY_KP_DIVIDE,181,"DIVIDE");map(GLFW_KEY_PRINT_SCREEN,183,"SYSRQ");map(GLFW_KEY_RIGHT_ALT,184,"RMENU");map(GLFW_KEY_PAUSE,197,"PAUSE");map(GLFW_KEY_HOME,199,"HOME");map(GLFW_KEY_UP,200,"UP");map(GLFW_KEY_PAGE_UP,201,"PRIOR");map(GLFW_KEY_LEFT,203,"LEFT");map(GLFW_KEY_RIGHT,205,"RIGHT");map(GLFW_KEY_END,207,"END");map(GLFW_KEY_DOWN,208,"DOWN");map(GLFW_KEY_PAGE_DOWN,209,"NEXT");map(GLFW_KEY_INSERT,210,"INSERT");map(GLFW_KEY_DELETE,211,"DELETE");map(GLFW_KEY_LEFT_SUPER,219,"LMETA");map(GLFW_KEY_RIGHT_SUPER,220,"RMETA");map(GLFW_KEY_MENU,221,"APPS");
    }
    private static void row(String letters,int start){for(int i=0;i<letters.length();i++)map(GLFW_KEY_A+letters.charAt(i)-'A',start+i,letters.substring(i,i+1));}
    private static void map(int key,int legacy,String name){keys[key]=legacy;names[legacy]=name;}
    public static void attach(long w){window=w;queue.clear();Arrays.fill(pressed,false);pending=null;glfwSetKeyCallback(w,(win,key,scan,action,mods)->onKey(key,action));glfwSetCharCallback(w,(win,code)->onChar(code));}
    private static void onKey(int key,int action){flush();discardRepeatChar=false;if(key<0||key>=keys.length)return;int code=keys[key];if(code==0)return;boolean down=action!=GLFW_RELEASE;pressed[code]=down;if(action==GLFW_REPEAT&&!repeatEnabled){discardRepeatChar=true;return;}pending=new Event(code,'\0',down,action==GLFW_REPEAT);}
    private static void onChar(int codepoint){if(discardRepeatChar){discardRepeatChar=false;return;}if(codepoint<0||codepoint>Character.MAX_CODE_POINT)return;char[] chars=Character.toChars(codepoint);if(pending!=null&&pending.down){Event p=pending;pending=null;enqueue(new Event(p.key,chars[0],true,p.repeat));for(int i=1;i<chars.length;i++)enqueue(new Event(0,chars[i],true,p.repeat));}else if(pending==null)for(char c:chars)enqueue(new Event(0,c,true,false));}
    private static void enqueue(Event e){if(queue.size()>=256)queue.removeFirst();queue.addLast(e);}
    private static void flush(){if(pending!=null){enqueue(pending);pending=null;}}
    public static void finishPoll(){flush();discardRepeatChar=false;}
    public static void focusLost(){flush();for(int i=0;i<pressed.length;i++)if(pressed[i]){pressed[i]=false;enqueue(new Event(i,'\0',false,false));}}
    public static void detach(){focusLost();queue.clear();window=0;}
    public static boolean isCreated(){return window!=0;} public static boolean isKeyDown(int key){return key>=0&&key<pressed.length&&pressed[key];}
    public static String getKeyName(int key){return key>=0&&key<names.length?names[key]:null;}
    public static void enableRepeatEvents(boolean value){repeatEnabled=value;}
    public static boolean next(){Event e=queue.pollFirst();if(e==null)return false;current=e;return true;}
    public static int getEventKey(){return current.key;} public static char getEventCharacter(){return current.character;} public static boolean getEventKeyState(){return current.down;} public static boolean isRepeatEvent(){return current.repeat;}
}

