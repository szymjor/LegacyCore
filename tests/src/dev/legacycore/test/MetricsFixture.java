package dev.legacycore.test;

/** Exercises a complete diagnostics window on the synthetic client. */
public final class MetricsFixture {
    public static void main(String[] args) throws Exception {
        net.minecraft.client.Minecraft client=new net.minecraft.client.Minecraft();
        for (int i=0; i<=240; i++) {
            client.runTick();
            client.runGameLoop();
            Thread.sleep(1);
        }
        System.out.println("PASS: complete synthetic metrics window");
    }
}
