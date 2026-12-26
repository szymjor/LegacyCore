package dev.legacycore.bootstrap;

import dev.legacycore.api.EventBus;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

final class SimpleEventBus implements EventBus {
    private static final Logger LOG = Logger.getLogger("LegacyCore.Events");
    private final ConcurrentHashMap<Class<?>, CopyOnWriteArrayList<Consumer<Object>>> listeners = new ConcurrentHashMap<>();

    @Override public <E> Subscription subscribe(Class<E> type, Consumer<? super E> listener) {
        Objects.requireNonNull(type, "eventType");
        Objects.requireNonNull(listener, "listener");
        CopyOnWriteArrayList<Consumer<Object>> list = listeners.computeIfAbsent(type, key -> new CopyOnWriteArrayList<>());
        Consumer<Object> adapter = event -> listener.accept(type.cast(event));
        list.add(adapter);
        return () -> list.remove(adapter);
    }

    boolean hasListeners(Class<?> type) {
        CopyOnWriteArrayList<Consumer<Object>> list = listeners.get(type);
        return list != null && !list.isEmpty();
    }

    void publish(Object event) {
        CopyOnWriteArrayList<Consumer<Object>> list = listeners.get(event.getClass());
        if (list == null) return;
        for (Consumer<Object> listener : list) {
            try { listener.accept(event); }
            catch (RuntimeException failure) {
                list.remove(listener);
                LOG.log(Level.WARNING, "Disabled failing listener for " + event.getClass().getSimpleName(), failure);
            }
        }
    }
}
