package co.astrada.client.webhooks;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;
import java.io.EOFException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Checks that a webhook came from Astrada. Hand-written; not generated.
 *
 * <p>Astrada delivers webhooks through Svix. Each delivery carries {@code webhook-id},
 * {@code webhook-timestamp} and {@code webhook-signature} headers (Svix also sends the same values as
 * {@code svix-id}, {@code svix-timestamp} and {@code svix-signature}). The signature is {@code v1,} +
 * base64(HMAC-SHA256(key, "{id}.{timestamp}.{body}")), where the key is the base64-decoded webhook
 * secret returned once by {@code POST /webhooks}.
 *
 * <pre>{@code
 * WebhookVerifier verifier = new WebhookVerifier(webhookSecret);
 * WebhookEvent event = verifier.verifyAndParse(rawBody, headers); // throws when it must not be handled
 * Transaction transaction = event.getTransaction(); // for transaction.created and .updated
 * }</pre>
 */
public class WebhookVerifier {
    private static final long DEFAULT_TOLERANCE_SECONDS = 300;

    private final byte[] key;
    private final long toleranceSeconds;

    public WebhookVerifier(String secret) {
        this(secret, DEFAULT_TOLERANCE_SECONDS);
    }

    /** @param toleranceSeconds largest accepted difference between the delivery time and now */
    public WebhookVerifier(String secret, long toleranceSeconds) {
        if (secret == null) {
            throw new IllegalArgumentException("secret is required");
        }
        String encoded = secret.startsWith("whsec_") ? secret.substring("whsec_".length()) : secret;
        try {
            this.key = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The webhook secret is not base64", e);
        }
        if (key.length == 0) {
            throw new IllegalArgumentException("The webhook secret is empty");
        }
        if (toleranceSeconds < 0) {
            throw new IllegalArgumentException("toleranceSeconds must be 0 or more");
        }
        this.toleranceSeconds = toleranceSeconds;
    }

    /**
     * Checks the signature and age of a delivery against the current time.
     *
     * @param payload the raw request body, exactly as received (do not parse and re-serialise it)
     * @param headers the request headers; names are matched case-insensitively
     */
    public void verify(String payload, Map<String, String> headers) throws WebhookVerificationException {
        verify(payload, headers, System.currentTimeMillis() / 1000L);
    }

    /**
     * Checks the delivery like {@link #verify(String, Map)} and returns it as an event with its
     * type ({@code webhook-event-type}) and body.
     *
     * @param payload the raw request body, exactly as received
     * @param headers the request headers; names are matched case-insensitively
     */
    public WebhookEvent verifyAndParse(String payload, Map<String, String> headers)
            throws WebhookVerificationException {
        return verifyAndParse(utf8(payload), headers);
    }

    /**
     * Same as {@link #verifyAndParse(String, Map)}, with the body's raw bytes. The signature is
     * computed over the bytes as received, so a body that is not valid UTF-8 still verifies; prefer
     * this when your framework gives you the bytes. The event's body is those bytes read as UTF-8.
     */
    public WebhookEvent verifyAndParse(byte[] rawBody, Map<String, String> headers)
            throws WebhookVerificationException {
        Objects.requireNonNull(rawBody, "rawBody");
        long sentAt = check(rawBody, headers, System.currentTimeMillis() / 1000L);
        String payload = new String(rawBody, StandardCharsets.UTF_8);
        String type = eventType(header(headers, "webhook-event-type", "webhook-event-type"), payload);
        return new WebhookEvent(header(headers, "webhook-id", "svix-id"), type, payload,
                java.time.Instant.ofEpochSecond(sentAt));
    }

    /**
     * The delivery's event type. The {@code webhook-event-type} header is not covered by the
     * signature (it covers the id, the timestamp and the body), so:
     * <ul>
     *   <li>When the signed body has a top-level {@code eventType}, that is the type, and a header
     *       that names another type is refused.</li>
     *   <li>When it has none (the body is the resource itself), the header is the type, and the
     *       body must have that type's shape ({@link EventType#fits}).</li>
     * </ul>
     * A refusal is a {@link WebhookEventTypeMismatchException}: do not handle the delivery; log it and answer
     * 2xx, since a retry would send the same delivery (unlike a bad signature, which gets 400).
     *
     * <p>Why the body's {@code eventType} wins: it is inside the signed payload, so only Astrada can
     * have set it for this delivery, while anyone who captured a delivery can resend it with another
     * header. That holds only while a top-level {@code eventType} means the delivery's type and is
     * never a field of the resource itself. The public Event types page shows each
     * body with a top-level {@code eventType} that is the delivery's type. WebhookTypeTrustTest checks
     * the models of the typed bodies (none may gain an {@code eventType} field) and the body sample of
     * every event type on that page (the JsonObject events have no model or schema), and fails if a
     * sample's top-level {@code eventType} is not its own type; this rule must then be revisited.
     */
    private static String eventType(String header, String payload) throws WebhookVerificationException {
        JsonElement body;
        try {
            body = JsonParser.parseString(payload);
        } catch (RuntimeException e) {
            return header; // not JSON: no type of its own; WebhookHandler.dispatch decides what happens
        }
        if (!body.isJsonObject()) {
            return header;
        }
        JsonElement signed = body.getAsJsonObject().get("eventType");
        if (signed != null && signed.isJsonPrimitive() && signed.getAsJsonPrimitive().isString()) {
            String bodyType = signed.getAsString();
            if (header != null && !header.equals(bodyType)) {
                throw new WebhookEventTypeMismatchException(header, bodyType);
            }
            return bodyType;
        }
        if (header != null && !EventType.of(header).fits(body.getAsJsonObject())) {
            throw new WebhookEventTypeMismatchException(header);
        }
        return header;
    }

    /** Same as {@link #verify(String, Map)}, with the current Unix time given; for tests. */
    public void verify(String payload, Map<String, String> headers, long nowSeconds)
            throws WebhookVerificationException {
        check(utf8(payload), headers, nowSeconds);
    }

    /** Same as {@link #verify(String, Map, long)}, with the body's raw bytes as received. */
    public void verify(byte[] rawBody, Map<String, String> headers, long nowSeconds)
            throws WebhookVerificationException {
        check(Objects.requireNonNull(rawBody, "rawBody"), headers, nowSeconds);
    }

    /** Same as {@link #verify(String, Map)}, with the body's raw bytes as received. */
    public void verify(byte[] rawBody, Map<String, String> headers) throws WebhookVerificationException {
        verify(rawBody, headers, System.currentTimeMillis() / 1000L);
    }

    /**
     * Throws {@link WebhookEvent.WebhookPayloadException#isNotJson} unless {@code payload} is strict
     * JSON: one value and nothing after it (Gson's own parser is lenient and would take a bare word).
     * It walks the value with {@link JsonReader#skipValue()}, which builds no tree and does not recurse,
     * so a deeply nested but valid body is not reported as "not JSON": only a syntax error (a
     * {@link MalformedJsonException}, an {@link EOFException} for an empty or cut-off body, or text
     * after the value) is. Anything else the reader throws is passed on unchanged.
     */
    static void requireJson(String payload) {
        try (JsonReader reader = new JsonReader(new StringReader(payload))) {
            reader.setLenient(false);
            reader.skipValue();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw WebhookEvent.WebhookPayloadException.notJson(
                        new MalformedJsonException("Text after the JSON value"));
            }
        } catch (MalformedJsonException | EOFException e) {
            throw WebhookEvent.WebhookPayloadException.notJson(e);
        } catch (IllegalStateException e) {
            // A strict reader reports some syntax errors (a bare word, for one) as IllegalStateException.
            throw WebhookEvent.WebhookPayloadException.notJson(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e); // a StringReader does not fail; kept for the compiler
        }
    }

    private static byte[] utf8(String payload) {
        return Objects.requireNonNull(payload, "payload").getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Checks the delivery and returns its {@code webhook-timestamp} (Unix seconds). The HMAC covers
     * {@code <id>.<timestamp>.} followed by the body's bytes exactly as received, never a decoded
     * and re-encoded string.
     */
    private long check(byte[] payload, Map<String, String> headers, long nowSeconds)
            throws WebhookVerificationException {
        String id = header(headers, "webhook-id", "svix-id");
        String timestamp = header(headers, "webhook-timestamp", "svix-timestamp");
        String signatures = header(headers, "webhook-signature", "svix-signature");
        if (id == null || timestamp == null || signatures == null) {
            throw new WebhookVerificationException(
                    "Missing webhook-id, webhook-timestamp or webhook-signature header");
        }

        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            throw new WebhookVerificationException("Invalid webhook-timestamp header");
        }
        // A range comparison with saturated bounds: no subtraction of the sent time, which an extreme
        // timestamp could overflow (Math.abs(Long.MIN_VALUE) is itself negative).
        long earliest = nowSeconds < Long.MIN_VALUE + toleranceSeconds ? Long.MIN_VALUE : nowSeconds - toleranceSeconds;
        long latest = nowSeconds > Long.MAX_VALUE - toleranceSeconds ? Long.MAX_VALUE : nowSeconds + toleranceSeconds;
        if (sentAt < earliest || sentAt > latest) {
            throw new WebhookVerificationException("The webhook timestamp is outside the accepted window");
        }

        byte[] expected = sign((id + "." + timestamp + ".").getBytes(StandardCharsets.UTF_8), payload);
        // The header can hold several space-separated "v1,<signature>" entries (during secret rotation).
        int start = 0;
        while (start <= signatures.length()) {
            int space = signatures.indexOf(' ', start);
            int end = space < 0 ? signatures.length() : space;
            String entry = signatures.substring(start, end);
            start = end + 1;
            int comma = entry.indexOf(',');
            if (comma < 0 || !"v1".equals(entry.substring(0, comma))) {
                continue;
            }
            byte[] received;
            try {
                received = Base64.getDecoder().decode(entry.substring(comma + 1));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (MessageDigest.isEqual(received, expected)) {
                return sentAt;
            }
        }
        throw new WebhookVerificationException("No matching webhook signature");
    }

    private byte[] sign(byte[] prefix, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(prefix);
            return mac.doFinal(body);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    private static String header(Map<String, String> headers, String name, String fallback) {
        String value = null;
        String other = null;
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            if (entry.getKey().equalsIgnoreCase(name)) {
                value = entry.getValue();
            } else if (entry.getKey().equalsIgnoreCase(fallback)) {
                other = entry.getValue();
            }
        }
        return value != null ? value : other;
    }

    /**
     * The delivery must not be handled: a bad or missing signature or a timestamp outside the window
     * (answer 400), or a body that does not fit its type ({@link WebhookEventTypeMismatchException}:
     * log it and answer 2xx, since a retry would send the same delivery).
     */
    public static class WebhookVerificationException extends Exception {
        public WebhookVerificationException(String message) {
            super(message);
        }
    }

    /**
     * The {@code webhook-event-type} header names a type whose body shape this body does not have, or
     * another type than the signed body's {@code eventType}. The header is not signed, so the delivery
     * is not given to any listener. Log it and answer 2xx: a retry would send the same delivery.
     */
    public static class WebhookEventTypeMismatchException extends WebhookVerificationException {
        private final String type;
        private final String bodyType;

        public WebhookEventTypeMismatchException(String type) {
            super("The body does not have the shape of a " + type + " event (webhook-event-type is not signed)");
            this.type = type;
            this.bodyType = null;
        }

        /** The header named {@code type} but the signed body's {@code eventType} is {@code bodyType}. */
        public WebhookEventTypeMismatchException(String type, String bodyType) {
            super("webhook-event-type says " + type + " but the signed body's eventType is " + bodyType);
            this.type = type;
            this.bodyType = bodyType;
        }

        /** The signed body's {@code eventType}, or null when the body has none and its shape did not fit. */
        public String getBodyType() {
            return bodyType;
        }

        /** The event type the header named. */
        public String getType() {
            return type;
        }
    }
}
