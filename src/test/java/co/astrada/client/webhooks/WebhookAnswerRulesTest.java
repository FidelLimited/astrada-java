package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The one set of webhook rules (2026-12-01): a signed body that is not JSON is a payload error, never
 * a verification error, whether or not a listener takes its type; a bad signature, a stale timestamp
 * and missing webhook headers are verification errors (400).
 */
class WebhookAnswerRulesTest {
    private static final String SECRET = "whsec_" + java.util.Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    private static Map<String, String> signed(String type, String body) {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
        headers.put("webhook-event-type", type);
        return headers;
    }

    @Test
    void aSignedBodyThatIsNotJsonIsAPayloadError() {
        String body = "<html>not json</html>";
        WebhookHandler typed = new WebhookHandler(SECRET).on(EventType.TRANSACTION_CREATED, (t, e) -> {
            throw new AssertionError("must not run");
        });
        WebhookHandler untyped = new WebhookHandler(SECRET);
        for (WebhookHandler handler : new WebhookHandler[] {typed, untyped}) {
            // Not JSON, a bare word (Gson's lenient parser would take it), an empty body, and text after JSON.
            for (String text : new String[] {body, "hello", "", "{} trailing"}) {
                WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                        () -> handler.handle(text, signed("transaction.created", text)), text);
                assertTrue(e.isNotJson(), text);
                assertNull(e.getFieldPath());
                assertTrue(e.getMessage().contains("not JSON"), e.getMessage());
            }
        }
        // JSON this SDK cannot read for its type is a payload error that is not "not JSON".
        WebhookEvent.WebhookPayloadException unreadable = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> typed.handle("{\"_links\":{\"self\":{\"href\":\"/transactions/1\"}},\"cardId\":{}}",
                        signed("transaction.created", "{\"_links\":{\"self\":{\"href\":\"/transactions/1\"}},\"cardId\":{}}")));
        assertFalse(unreadable.isNotJson());
        // The byte[] form too, and a body that is not even UTF-8.
        byte[] raw = {(byte) 0xff, '{'};
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, raw);
        headers.put("webhook-event-type", "transaction.created");
        assertThrows(WebhookEvent.WebhookPayloadException.class, () -> untyped.handle(raw, headers));
    }

    @Test
    void anOtherwiseListenerStillReceivesANonJsonBodyAsIn302() throws Exception {
        // 3.0.2 handed a signed non-JSON body to otherwise(...) when no typed listener took its type,
        // and verifyAndParse returned it. Both stay.
        String body = "<html>not json</html>";
        java.util.List<String> got = new java.util.ArrayList<>();
        WebhookHandler handler = new WebhookHandler(SECRET)
                .on(EventType.TRANSACTION_UPDATED, (t, e) -> { throw new AssertionError("must not run"); })
                .otherwise((event, same) -> got.add(event.getType() + " " + event.getPayload()));
        assertTrue(handler.handle(body, signed("transaction.created", body)));
        assertEquals(java.util.Arrays.asList("transaction.created " + body), got);
        WebhookEvent event = new WebhookVerifier(SECRET).verifyAndParse(body, signed("transaction.created", body));
        assertEquals(body, event.getPayload());
        // A typed listener for that type still gets no non-JSON body: payload error, isNotJson().
        WebhookHandler typedToo = new WebhookHandler(SECRET)
                .on(EventType.TRANSACTION_CREATED, (t, e) -> { throw new AssertionError("must not run"); })
                .otherwise((e, same) -> { throw new AssertionError("must not run"); });
        WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> typedToo.handle(body, signed("transaction.created", body)));
        assertTrue(e.isNotJson());
    }

    @Test
    void badSignatureStaleTimestampAndMissingHeadersAreVerificationErrors() {
        String body = "{\"id\":\"x\"}";
        WebhookHandler handler = new WebhookHandler(SECRET);
        Map<String, String> forged = signed("future.event", body);
        forged.put("webhook-signature", "v1,AAAA");
        Map<String, String> stale = WebhookTestSigner.sign(SECRET, body, "msg_1", 1_000_000_000L);
        Map<String, String> missing = signed("future.event", body);
        missing.remove("webhook-id");
        for (Map<String, String> headers : java.util.Arrays.asList(forged, stale, missing)) {
            WebhookVerifier.WebhookVerificationException e = assertThrows(
                    WebhookVerifier.WebhookVerificationException.class, () -> handler.handle(body, headers));
            assertFalse(e instanceof WebhookVerifier.WebhookEventTypeMismatchException);
        }
        // A bad signature on a body that is not JSON is still a verification error: the check runs first.
        Map<String, String> forgedText = signed("future.event", "not json");
        forgedText.put("webhook-signature", "v1,AAAA");
        assertThrows(WebhookVerifier.WebhookVerificationException.class, () -> handler.handle("not json", forgedText));
    }

    @Test
    void aDeeplyNestedValidBodyIsNotCalledNotJson() throws Exception {
        // The check walks the body with skipValue (no tree, no recursion), so only a syntax error is
        // "not JSON"; a valid body nested far deeper than any Astrada event still passes it.
        StringBuilder deep = new StringBuilder();
        int depth = 5000;
        for (int i = 0; i < depth; i++) {
            deep.append("{\"a\":");
        }
        deep.append("1");
        for (int i = 0; i < depth; i++) {
            deep.append('}');
        }
        String body = deep.toString();
        java.util.concurrent.atomic.AtomicReference<String> seen = new java.util.concurrent.atomic.AtomicReference<>();
        WebhookHandler handler = new WebhookHandler(SECRET).otherwise((event, same) -> seen.set(event.getType()));
        // Checked against Gson 2.10.1 (the version this SDK ships), which has no nesting limit.
        assertTrue(handler.handle(body, signed("future.event", body)));
        assertEquals("future.event", seen.get());
    }
}
