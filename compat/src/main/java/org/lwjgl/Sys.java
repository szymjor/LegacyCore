package org.lwjgl;
import java.awt.Desktop;
import java.net.URI;
public final class Sys {
    private Sys() {}
    public static long getTime() { return System.nanoTime()/1_000_000L; }
    public static long getTimerResolution() { return 1000L; }
    public static String getVersion() {
        try (var jar=new java.util.jar.JarFile(java.nio.file.Path.of(Version.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toFile())) {
            var attributes=jar.getManifest().getMainAttributes();
            String version=attributes.getValue("Specification-Version"), build=attributes.getValue("Implementation-Version");
            return version+(build!=null?"+"+build.replace("build ",""):"");
        } catch(Exception e) { return Version.getVersion(); }
    }
    public static boolean openURL(String url) {
        try { Desktop.getDesktop().browse(URI.create(url)); return true; } catch(Exception e) { return false; }
    }
}

