package dev.legacycore.api;
/** Called before class definition. Return null to leave bytes unchanged. */
@FunctionalInterface
public interface ClassTransformer {
    byte[] transform(String binaryName, byte[] bytecode) throws Exception;
}
