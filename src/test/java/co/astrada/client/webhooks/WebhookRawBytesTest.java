package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

/**
 * The signature is HMAC-SHA256 over "<id>.<timestamp>." followed by the body's raw bytes, never a
 * decoded string. A body that is not valid UTF-8 (the byte 0xff) shows the difference: decoding it
 * replaces the byte, so only the byte[] path can verify it.
 */
class WebhookRawBytesTest {
    private static final byte[] KEY = "standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8);
    private static final String SECRET = "whsec_" + Base64.getEncoder().encodeToString(KEY);
    private static final byte[] BODY = {(byte) 0xff};

    @Test
    void signingCoversTheRawBytes() throws Exception {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, BODY, "msg_1", 1_700_000_000L);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
        mac.update("msg_1.1700000000.".getBytes(StandardCharsets.UTF_8));
        String expected = "v1," + Base64.getEncoder().encodeToString(mac.doFinal(BODY));
        assertEquals(expected, headers.get("webhook-signature"));
    }

    @Test
    void verificationCoversTheRawBytes() throws Exception {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, BODY, "msg_1", 1_700_000_000L);
        WebhookVerifier verifier = new WebhookVerifier(SECRET);
        verifier.verify(BODY, headers, 1_700_000_000L); // passes
        // The same delivery read as text first no longer matches: 0xff became U+FFFD.
        String decoded = new String(BODY, StandardCharsets.UTF_8);
        assertThrows(WebhookVerifier.WebhookVerificationException.class,
                () -> verifier.verify(decoded, headers, 1_700_000_000L));
        // The handler's byte[] form checks the same bytes: the signature passes, so with no listener the
        // 0xff body is a payload error (not JSON), not a verification error.
        Map<String, String> now = WebhookTestSigner.sign(SECRET, BODY);
        now.put("webhook-event-type", "future.event");
        WebhookHandler handler = new WebhookHandler(SECRET);
        WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> handler.handle(BODY, now));
        assertEquals(true, e.isNotJson());
    }
}
