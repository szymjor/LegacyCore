import org.lwjgl.Version;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import java.nio.ByteBuffer;

/** Standalone native smoke test. Never substitutes for Minecraft integration testing. */
public class Lwjgl3Probe {
    public static void main(String[] args) {
        System.out.println("LWJGL " + Version.getVersion());
        if (!GLFW.glfwInit()) throw new IllegalStateException("GLFW initialization failed");
        long window = 0;
        try {
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 2);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 1);
            window = GLFW.glfwCreateWindow(64, 64, "LegacyCore native smoke test", 0, 0);
            if (window == 0) throw new IllegalStateException("OpenGL window creation failed");
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            GL11.glClearColor(1f, 0f, 0f, 1f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer pixel = stack.malloc(4);
                GL11.glReadPixels(0, 0, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixel);
                if ((pixel.get(0) & 255) != 255 || pixel.get(1) != 0 || pixel.get(2) != 0)
                    throw new AssertionError("Unexpected rendered pixel");
            }
            System.out.println("PASS: GLFW and OpenGL pixel readback; " + GL11.glGetString(GL11.GL_RENDERER));
            GLFW.glfwPollEvents();
            GLFW.glfwSwapBuffers(window);
        } finally {
            if (window != 0) { GL.setCapabilities(null); GLFW.glfwDestroyWindow(window); }
            GLFW.glfwTerminate();
        }
        long device = ALC10.alcOpenDevice((ByteBuffer)null);
        if (device == 0) throw new IllegalStateException("OpenAL default device unavailable");
        try {
            ALC.createCapabilities(device);
            long context = ALC10.alcCreateContext(device, (java.nio.IntBuffer)null);
            if (context == 0) throw new IllegalStateException("OpenAL context creation failed");
            ALC10.alcDestroyContext(context);
            System.out.println("PASS: OpenAL device and context");
        } finally { ALC10.alcCloseDevice(device); }
    }
}
