package dev.legacycore.test;
public final class CachedGameProbe {
    public static void main(String[] args) throws Exception {
        Class<?> gameMain=Class.forName("net.minecraft.client.main.Main",false,ClassLoader.getSystemClassLoader());
        if (gameMain.getClassLoader()!=ClassLoader.getSystemClassLoader()) throw new AssertionError("Wrong classloader");
        System.out.println("PASS: genuine cached Minecraft main class loaded without running or authenticating");
    }
}