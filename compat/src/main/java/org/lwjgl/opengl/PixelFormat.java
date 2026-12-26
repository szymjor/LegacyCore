package org.lwjgl.opengl;
public final class PixelFormat {
    final int depthBits;
    public PixelFormat(){this(8);}
    private PixelFormat(int depth){if(depth<0)throw new IllegalArgumentException("Negative depth size");depthBits=depth;}
    public PixelFormat withDepthBits(int bits){return new PixelFormat(bits);}
}
