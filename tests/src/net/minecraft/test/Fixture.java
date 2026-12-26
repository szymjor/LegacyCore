package net.minecraft.test;
public final class Fixture {
    public static void main(String[] args) {
        if(!"PATCHED".equals(value())) throw new AssertionError("Transformation missing: "+value());
        if(!"ok".equals(System.getProperty("legacycore.test.first"))) throw new AssertionError("Dependency order");
        if(!"ok".equals(System.getProperty("legacycore.test.second"))) throw new AssertionError("Mod initialization missing");
        if(args.length!=3 || !args[2].equals("sentinel")) throw new AssertionError("Arguments changed");
        net.minecraft.client.Minecraft client=new net.minecraft.client.Minecraft();
        client.runTick(); client.runTick();
        client.runGameLoop();
        try { Thread.sleep(2); } catch (InterruptedException e) { throw new AssertionError(e); }
        client.runGameLoop();
        if(!"2".equals(System.getProperty("legacycore.test.ticks"))) throw new AssertionError("Tick hook missing");
        if(!"1".equals(System.getProperty("legacycore.test.frames"))) throw new AssertionError("Frame hook missing");
        if(!"1".equals(System.getProperty("legacycore.test.errors"))) throw new AssertionError("Faulty listener not disabled");
        System.out.println("PASS: client hooks, frame timing, listener isolation and unsubscribe");
        System.out.println("PASS: game main, mods, dependency order, transform, argument forwarding");
    }
    static String value(){return "VANILLA";}
}
