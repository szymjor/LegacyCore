package net.minecraft.test;
public final class Fixture {
    public static void main(String[] args) {
        if(!"PATCHED".equals(value())) throw new AssertionError("Transformation missing: "+value());
        if(!"ok".equals(System.getProperty("legacycore.test.first"))) throw new AssertionError("Dependency order");
        if(!"ok".equals(System.getProperty("legacycore.test.second"))) throw new AssertionError("Mod initialization missing");
        if(args.length!=3 || !args[2].equals("sentinel")) throw new AssertionError("Arguments changed");
        System.out.println("PASS: game main, mods, dependency order, transform, argument forwarding");
    }
    static String value(){return "VANILLA";}
}
