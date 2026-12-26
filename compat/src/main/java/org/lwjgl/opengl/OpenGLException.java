package org.lwjgl.opengl;
public class OpenGLException extends RuntimeException {
    public OpenGLException(){super();}
    public OpenGLException(String s){super(s);}
    public OpenGLException(String s,Throwable t){super(s,t);}
    public OpenGLException(Throwable t){super(t);}
    public OpenGLException(int error){super("OpenGL error "+error);}
}
