package org.lwjgl;
public class LWJGLException extends Exception {
    public LWJGLException() { super(); }
    public LWJGLException(String s) { super(s); }
    public LWJGLException(String s, Throwable t) { super(s,t); }
    public LWJGLException(Throwable t) { super(t); }
}
