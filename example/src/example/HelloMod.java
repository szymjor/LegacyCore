package example;
import dev.legacycore.api.*;
public final class HelloMod implements Mod {
    public void initialize(ModContext context) {
        context.logger().info("Hello from an independent mod!");
    }
}
