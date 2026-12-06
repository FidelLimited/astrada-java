package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.astrada.client.webhooks.WebhookVerifier.WebhookVerificationException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The signature header is read entry by entry, split on single spaces without a regular expression. */
class WebhookSignatureHeaderTest {
    // The Astrada delivery of WebhookVerifierTest.
    private static final String SECRET = "OGYxNGU0NWYtY2VlYS00NjdhLTlkMmItMWEyYjNjNGQ1ZTZm"; // gitleaks:allow (test vector)
    private static final String ID = "msg_2Qh7Yx0Example";
    private static final long TIMESTAMP = 1764000000L;
    private static final String BODY = "{\"type\":\"transaction.created\",\"data\":{\"id\":\"txn-1\"}}";
    private static final String SIGNATURE = "v1,ugIbG2sIrsoxOkgpZ737QRM1NgtSDpGCDnpIVrDPAtE=";
    private static final String OTHER = "v1,bm90IHRoZSBzaWduYXR1cmU=";

    private static void verify(String signatureHeader) throws WebhookVerificationException {
        Map<String, String> headers = new HashMap<>();
        headers.put("webhook-id", ID);
        headers.put("webhook-timestamp", Long.toString(TIMESTAMP));
        headers.put("webhook-signature", signatureHeader);
        new WebhookVerifier(SECRET).verify(BODY, headers, TIMESTAMP);
    }

    @Test
    void theMatchingEntryCanBeAnywhere() {
        assertDoesNotThrow(() -> verify(SIGNATURE + " " + OTHER));
        assertDoesNotThrow(() -> verify(OTHER + " " + OTHER + " " + SIGNATURE));
    }

    @Test
    void emptyEntriesFromExtraSpacesAreSkipped() {
        assertDoesNotThrow(() -> verify("  " + OTHER + "   " + SIGNATURE + "  "));
        assertDoesNotThrow(() -> verify(SIGNATURE + " "));
        assertThrows(WebhookVerificationException.class, () -> verify(""));
        assertThrows(WebhookVerificationException.class, () -> verify("   "));
    }

    @Test
    void otherVersionsMalformedEntriesAndBadBase64AreSkipped() {
        String raw = SIGNATURE.substring(3);
        assertDoesNotThrow(() -> verify("v2," + raw + " nocomma v1,!!! " + SIGNATURE));
        assertThrows(WebhookVerificationException.class, () -> verify("v2," + raw));
        assertThrows(WebhookVerificationException.class, () -> verify(raw));
        // A tab is not a separator, as before.
        assertThrows(WebhookVerificationException.class, () -> verify(OTHER + "\t" + SIGNATURE));
    }
}
