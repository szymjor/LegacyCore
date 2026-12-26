package dev.legacycore.api;

import java.util.function.Consumer;

/** Synchronous client-thread event subscriptions. */
public interface EventBus {
    <E> Subscription subscribe(Class<E> eventType, Consumer<? super E> listener);

    interface Subscription extends AutoCloseable {
        @Override void close();
    }
}
