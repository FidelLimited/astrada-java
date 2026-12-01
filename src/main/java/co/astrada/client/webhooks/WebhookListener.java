package co.astrada.client.webhooks;

/**
 * Receives one webhook event type, with its body already read as {@code T}. Hand-written.
 *
 * @param <T> the body's class (see {@link EventType})
 */
@FunctionalInterface
public interface WebhookListener<T> {
    /**
     * @param data the body, typed
     * @param event the delivery: id (to skip duplicates), type, timestamp and raw body
     */
    void onEvent(T data, WebhookEvent event);
}
