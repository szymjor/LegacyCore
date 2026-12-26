package testmods;
import dev.legacycore.api.*;
public final class First implements Mod {
    public void initialize(ModContext c) { System.setProperty("legacycore.test.first","ok"); }
}
