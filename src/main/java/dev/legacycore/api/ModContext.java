package dev.legacycore.api;
import java.nio.file.Path;
import java.util.logging.Logger;
public interface ModContext {
    String id();
    Path gameDirectory();
    Logger logger();
    void registerTransformer(ClassTransformer transformer);
}
