import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.lang.reflect.Method;
import static org.lwjgl.glfw.GLFW.*;
/** Test the adapter's synchronous key/character delivery, not physical input-to-photon latency. */
public class InputProbe {
    private static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        Method key=Keyboard.class.getDeclaredMethod("onKey",int.class,int.class), character=Keyboard.class.getDeclaredMethod("onChar",int.class);
        key.setAccessible(true);character.setAccessible(true);
        key.invoke(null,GLFW_KEY_W,GLFW_PRESS);character.invoke(null,(int)'w');Keyboard.finishPoll();
        require(Keyboard.isKeyDown(17),"W key state");require(Keyboard.next(),"press missing");require(Keyboard.getEventKey()==17&&Keyboard.getEventCharacter()=='w'&&Keyboard.getEventKeyState(),"press/char not merged");
        Keyboard.enableRepeatEvents(false);key.invoke(null,GLFW_KEY_W,GLFW_REPEAT);character.invoke(null,(int)'w');Keyboard.finishPoll();require(!Keyboard.next(),"unwanted repeat");
        Keyboard.enableRepeatEvents(true);key.invoke(null,GLFW_KEY_W,GLFW_REPEAT);character.invoke(null,(int)'w');Keyboard.finishPoll();require(Keyboard.next()&&Keyboard.isRepeatEvent(),"repeat missing");
        key.invoke(null,GLFW_KEY_W,GLFW_RELEASE);Keyboard.finishPoll();require(Keyboard.next()&&!Keyboard.getEventKeyState()&&!Keyboard.isKeyDown(17),"release missing");
        key.invoke(null,GLFW_KEY_A,GLFW_PRESS);Keyboard.finishPoll();require(Keyboard.next(),"A press missing");Keyboard.focusLost();require(Keyboard.next()&&!Keyboard.isKeyDown(30)&&!Keyboard.getEventKeyState(),"focus loss did not release key");
        Method move=Mouse.class.getDeclaredMethod("move",double.class,double.class);move.setAccessible(true);
        move.invoke(null,100d,200d);move.invoke(null,104d,197d);
        require(Mouse.getDX()==4&&Mouse.getDY()==3,"mouse relative movement changed");
        require(Mouse.next()&&Mouse.getEventX()==100,"first mouse event missing");
        require(Mouse.next()&&Mouse.getEventX()==104&&!Mouse.next(),"mouse event order");
        require(Mouse.getDX()==0&&Mouse.getDY()==0,"mouse deltas were not consumed");
        var deadline=org.lwjgl.opengl.Display.class.getDeclaredField("nextFrame"); deadline.setAccessible(true);
        var rate=org.lwjgl.opengl.Display.class.getDeclaredField("syncRate"); rate.setAccessible(true);
        rate.setInt(null,120);deadline.setLong(null,System.nanoTime()-50_000_000L);
        long old=deadline.getLong(null);org.lwjgl.opengl.Display.sync(120);long now=System.nanoTime();
        require(deadline.getLong(null)>old&&deadline.getLong(null)<=now,"late frame acquired an unnecessary pacing delay");
        System.out.println("PASS: input event order, mouse deltas and no additional pacing wait on a missed deadline");
    }
}


