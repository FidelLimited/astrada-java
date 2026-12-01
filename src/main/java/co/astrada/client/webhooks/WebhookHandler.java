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
 * // WebhookEventTypeMismatchException: log it, answer 2xx. Other WebhookVerificationException: 400.
 * // Listener exceptions pass through unchanged.
 * }</pre>
 *
 * <p>Answer 400 for a {@link WebhookVerificationException} (bad signature or timestamp), except a
 * {@link WebhookVerifier.WebhookEventTypeMismatchException} (the body does not fit its type): keep
 * that one and answer 2xx without handling it, since a retry would send the same delivery. A
 * {@link WebhookEvent.WebhookPayloadException} for a signed body that is not JSON (thrown when a typed
 * listener or no listener would take it; an {@code otherwise} listener receives it instead): keep it
 * and answer 2xx too. For one on a JSON body this SDK cannot read, store the delivery and answer 5xx, as
 * {@link WebhookEvent#getData(Class)} explains.
 *
 * <p>Keep listeners short: record or queue the event, then return. Answer 2xx as soon as handling
 * returns, and do slow work afterwards.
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
     * @throws WebhookVerificationException the signature or timestamp check failed (answer 400), or,
     *     as a {@link WebhookVerifier.WebhookEventTypeMismatchException}, the body does not fit its
     *     type (log it and answer 2xx without handling it)
     * @throws WebhookEvent.WebhookPayloadException the signed body is not JSON and a typed listener, or
     *     no listener, would take it ({@code isNotJson()}; an {@code otherwise} listener receives it
     *     instead), or the body does not fit its type's model (unchecked)
     */
    public boolean handle(String payload, Map<String, String> headers) throws WebhookVerificationException {
        return dispatch(verifier.verifyAndParse(payload, headers));
    }

    /**
     * Same as {@link #handle(String, Map)}, with the body's raw bytes as received: the signature is
     * checked over those bytes, so prefer this when your framework gives you the bytes.
     */
    public boolean handle(byte[] rawBody, Map<String, String> headers) throws WebhookVerificationException {
        return dispatch(verifier.verifyAndParse(rawBody, headers));
    }

    /** Calls the listener for an event you already verified, or read with {@link WebhookEvent#parseStored}. */
    public boolean dispatch(WebhookEvent event) {
        Registration<?> registration;
        synchronized (this) {
            registration = event.getType() == null ? null : listeners.get(event.getType());
        }
        if (registration != null) {
            // A typed listener cannot be given a body that is not JSON (3.0.2 threw here too): it is
            // a payload error with isNotJson(), so the receiver keeps it and answers 2xx.
            WebhookVerifier.requireJson(event.getPayload());
            Object data = co.astrada.client.Strictness.read(strict, () -> registration.read(event));
            registration.deliver(data, event);
            return true;
        }
        WebhookListener<WebhookEvent> fallback = otherwise;
        if (fallback != null) {
            // As in 3.0.2: the otherwise listener gets every delivery no typed listener takes, a body
            // that is not JSON included (event.getPayload() is the text as received).
            fallback.onEvent(event, event);
            return true;
        }
        // No listener would receive it: a body that is not JSON is a payload error with isNotJson()
        // (keep it, answer 2xx) rather than a silent false.
        WebhookVerifier.requireJson(event.getPayload());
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
