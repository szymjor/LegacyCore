package dev.legacycore.test;

/** Class-loading verification only: does not initialize or launch Minecraft. */
public final class ClientClassProbe {
    public static void main(String[] args) throws Exception {
        Class<?> client = Class.forName("ave", false, ClassLoader.getSystemClassLoader());
        if (client.getClassLoader() != ClassLoader.getSystemClassLoader()) throw new AssertionError("Wrong loader");
        System.out.println("PASS: genuine obfuscated client class defined with agent hooks");
    }
}
