package dev.legacycore.bootstrap;

import dev.legacycore.api.ClientTickEvent;
import dev.legacycore.api.FrameEvent;

/** Entry points called by the injected client code. */
public final class ClientHooks {
    private static volatile SimpleEventBus bus;
    private static long lastFrame;
    private static final boolean PROFILE_CHUNKS = Boolean.getBoolean("legacycore.profileChunks");
    private ClientHooks() {}

    static void install(SimpleEventBus events) {
        lastFrame = 0;
        bus = events;
    }

    public static void onTickStart() {
        SimpleEventBus events = bus;
        if (events != null && events.hasListeners(ClientTickEvent.class)) events.publish(ClientTickEvent.START);
    }

    public static void onFrameStart() {
        if (PROFILE_CHUNKS) ChunkProfiler.reportIfDue();
        SimpleEventBus events = bus;
        if (events == null || !events.hasListeners(FrameEvent.class)) {
            lastFrame = 0;
            return;
        }
        long now = System.nanoTime();
        long previous = lastFrame;
        lastFrame = now;
        if (previous != 0 && now - previous > 0) events.publish(new FrameEvent(now - previous));
    }
}
