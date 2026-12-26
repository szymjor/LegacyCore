package dev.legacycore.api;

/** Fired immediately before a client tick begins. */
public final class ClientTickEvent {
    public static final ClientTickEvent START = new ClientTickEvent();
    private ClientTickEvent() {}
}
