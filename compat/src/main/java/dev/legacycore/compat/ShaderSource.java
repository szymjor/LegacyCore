package dev.legacycore.compat;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.ARBShaderObjects;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
public final class ShaderSource {
    private static ByteBuffer direct(ByteBuffer source){if(source.isDirect())return source;return org.lwjgl.BufferUtils.createByteBuffer(source.remaining()).put(source.duplicate()).flip();}
    public static void glShaderSource(int shader,ByteBuffer source){source=direct(source);try(MemoryStack s=MemoryStack.stackPush()){
        GL20.glShaderSource(shader,s.pointers(MemoryUtil.memAddress(source)),s.ints(source.remaining()));}}
    public static void glShaderSourceARB(int shader,ByteBuffer source){source=direct(source);try(MemoryStack s=MemoryStack.stackPush()){
        ARBShaderObjects.glShaderSourceARB(shader,s.pointers(MemoryUtil.memAddress(source)),s.ints(source.remaining()));}}
}

