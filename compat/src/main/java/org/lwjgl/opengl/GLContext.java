package org.lwjgl.opengl;
public final class GLContext {
    private static GLCapabilities previous;
    private static ContextCapabilities snapshot;
    public static ContextCapabilities getCapabilities(){GLCapabilities current=GL.getCapabilities();if(current!=previous){snapshot=new ContextCapabilities(current);previous=current;}return snapshot;}
    static void clear(){previous=null;snapshot=null;}
}
