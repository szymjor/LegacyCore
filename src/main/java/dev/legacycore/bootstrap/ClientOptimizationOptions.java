package dev.legacycore.bootstrap;

/** One opt-in bundle; independent explicit properties take precedence. */
final class ClientOptimizationOptions {
    private ClientOptimizationOptions() {}
    static boolean enabled(String feature) {
        String explicit = System.getProperty("legacycore." + feature);
        return explicit == null ? Boolean.getBoolean("legacycore.clientOptimizations") :
            Boolean.parseBoolean(explicit);
    }
}
