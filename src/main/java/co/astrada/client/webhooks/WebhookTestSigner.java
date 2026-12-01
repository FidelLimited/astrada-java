package co.astrada.client.webhooks;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs a webhook body the way Astrada does, for testing your own webhook endpoint without a real
 * delivery. Hand-written; not generated. The headers it returns pass {@link WebhookVerifier} and
 * {@link WebhookHandler} with the same secret.
 *
 * <pre>{@code
 * String body = "{\"id\":\"...\"}";
 * Map<String, String> headers = WebhookTestSigner.sign(System.getenv("ASTRADA_WEBHOOK_SECRET"), body);
 * headers.put("webhook-event-type", "transaction.created");
 * // POST body with these headers to your endpoint, or call your handler directly.
 * }</pre>
 *
 * <p>For tests only: use a test secret, never your endpoint's real one, in test code.
 */
public final class WebhookTestSigner {
    private WebhookTestSigner() {}

    /**
     * The {@code webhook-id}, {@code webhook-timestamp} (now) and {@code webhook-signature} headers
     * for {@code body}. The map is mutable, so you can add {@code webhook-event-type}.
     *
     * @param secret the signing secret, with or without its {@code whsec_} prefix (base64)
     * @param body the exact body you will send
     */
    public static Map<String, String> sign(String secret, String body) {
        return sign(secret, body, "msg_" + UUID.randomUUID().toString().replace("-", ""),
                System.currentTimeMillis() / 1000L);
    }

    /** Same as {@link #sign(String, String)}, with the id and the Unix time given. */
    public static Map<String, String> sign(String secret, String body, String id, long timestampSeconds) {
        Objects.requireNonNull(body, "body");
        return sign(secret, body.getBytes(StandardCharsets.UTF_8), id, timestampSeconds);
    }

    /** Same as {@link #sign(String, String)}, for a body given as raw bytes (signed as they are). */
    public static Map<String, String> sign(String secret, byte[] body) {
        return sign(secret, body, "msg_" + UUID.randomUUID().toString().replace("-", ""),
                System.currentTimeMillis() / 1000L);
    }

    /**
     * Same as {@link #sign(String, String, String, long)}, for a body given as raw bytes. The HMAC
     * covers {@code <id>.<timestamp>.} followed by those bytes, as Astrada signs a delivery.
     */
    public static Map<String, String> sign(String secret, byte[] body, String id, long timestampSeconds) {
        Objects.requireNonNull(secret, "secret");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(id, "id");
        String key = secret.startsWith("whsec_") ? secret.substring("whsec_".length()) : secret;
        byte[] keyBytes = Base64.getDecoder().decode(key);
        String timestamp = Long.toString(timestampSeconds);
        byte[] signature;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            mac.update((id + "." + timestamp + ".").getBytes(StandardCharsets.UTF_8));
            signature = mac.doFinal(body);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("webhook-id", id);
        headers.put("webhook-timestamp", timestamp);
        headers.put("webhook-signature", "v1," + Base64.getEncoder().encodeToString(signature));
        return headers;
    }
}
