package co.astrada.client.webhooks;

import co.astrada.client.webhooks.WebhookVerifier.WebhookVerificationException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Verifies a webhook delivery and calls the listener for its event type, with the body typed.
 * Hand-written; not generated. Safe to share between threads once set up.
 *
 * <pre>{@code
 * WebhookHandler webhooks = new WebhookHandler(System.getenv("ASTRADA_WEBHOOK_SECRET"));
 * webhooks.on(EventType.TRANSACTION_CREATED, (transaction, event) ->
 *         System.out.println(event.getId() + " " + transaction.getId()));
 * webhooks.on(EventType.CARDHOLDER_UPDATED, (cardholder, event) -> System.out.println(cardholder.getCardId()));
 *
 * // In your HTTP endpoint, with the raw body and the request headers:
 * boolean handled = webhooks.handle(body, headers); // false: no listener for this type
 * // WebhookVerificationException (checked): answer 400. Listener exceptions pass through unchanged.
 * }</pre>
 *
 * <p>Answer 400 for a {@link WebhookVerificationException}. For a
 * {@link WebhookEvent.WebhookPayloadException} (a body this SDK cannot read), store the delivery and
 * answer 5xx, as {@link WebhookEvent#getData(Class)} explains.
 */
public final class WebhookHandler {
    private final WebhookVerifier verifier;
    private final Map<String, Registration<?>> listeners = new LinkedHashMap<>();
    private volatile WebhookListener<WebhookEvent> otherwise;
    private volatile boolean strict;

    /** A handler that checks signatures with your endpoint's signing secret ({@code whsec_...}). */
    public WebhookHandler(String secret) {
        this(new WebhookVerifier(secret));
    }

    /** A handler using a verifier you set up (another age tolerance, for example). */
    public WebhookHandler(WebhookVerifier verifier) {
        this.verifier = Objects.requireNonNull(verifier, "verifier");
    }

    /** Calls {@code listener} for every delivery of {@code type}; a second call for one type replaces the first. */
    public synchronized <T> WebhookHandler on(EventType<T> type, WebhookListener<? super T> listener) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(listener, "listener");
        listeners.put(type.getName(), new Registration<T>(type, listener));
        return this;
    }

    /**
     * Strict reading (default off). Off: a body missing a field the API definition requires reads
     * that field as null, so no event is lost over one field. On: such a body throws
     * {@link WebhookEvent.WebhookPayloadException}, whose {@code getFieldPath()} names the field.
     */
    public WebhookHandler strict(boolean strict) {
        this.strict = strict;
        return this;
    }

    /** Calls {@code listener} for deliveries of a type with no listener of its own. */
    public WebhookHandler otherwise(WebhookListener<WebhookEvent> listener) {
        this.otherwise = listener;
        return this;
    }

    /**
     * Verifies the delivery, then calls its type's listener.
     *
     * @param payload the raw request body, exactly as received
     * @param headers the request headers
     * @return true when a listener ran
     * @throws WebhookVerificationException the signature, timestamp or event type check failed:
     *     answer 400
     * @throws WebhookEvent.WebhookPayloadException the body does not fit its type's model (unchecked)
     */
    public boolean handle(String payload, Map<String, String> headers) throws WebhookVerificationException {
        return dispatch(verifier.verifyAndParse(payload, headers));
    }

    /** Calls the listener for an event you already verified, or read with {@link WebhookEvent#parseStored}. */
    public boolean dispatch(WebhookEvent event) {
        Registration<?> registration;
        synchronized (this) {
            registration = event.getType() == null ? null : listeners.get(event.getType());
        }
        if (registration != null) {
            Object data = co.astrada.client.Strictness.read(strict, () -> registration.read(event));
            registration.deliver(data, event);
            return true;
        }
        WebhookListener<WebhookEvent> fallback = otherwise;
        if (fallback != null) {
            fallback.onEvent(event, event);
            return true;
        }
        return false;
    }

    private static final class Registration<T> {
        private final EventType<T> type;
        private final WebhookListener<? super T> listener;

        Registration(EventType<T> type, WebhookListener<? super T> listener) {
            this.type = type;
            this.listener = listener;
        }

        T read(WebhookEvent event) {
            return event.getData(type);
        }

        @SuppressWarnings("unchecked")
        void deliver(Object data, WebhookEvent event) {
            listener.onEvent((T) data, event);
        }
    }
}
