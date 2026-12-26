package org.lwjgl.opengl;
public final class DisplayMode {
    private final int width,height,bpp,frequency;
    public DisplayMode(int width,int height){this(width,height,0,0);}
    public DisplayMode(int width,int height,int bpp,int frequency){this.width=width;this.height=height;this.bpp=bpp;this.frequency=frequency;}
    public int getWidth(){return width;} public int getHeight(){return height;} public int getBitsPerPixel(){return bpp;} public int getFrequency(){return frequency;}
    public boolean isFullscreenCapable(){return frequency>0;}
    @Override public boolean equals(Object o){return o instanceof DisplayMode d&&width==d.width&&height==d.height&&bpp==d.bpp&&frequency==d.frequency;}
    @Override public int hashCode(){return java.util.Objects.hash(width,height,bpp,frequency);}
    @Override public String toString(){return width+" x "+height+" x "+bpp+" @"+frequency+"Hz";}
}
