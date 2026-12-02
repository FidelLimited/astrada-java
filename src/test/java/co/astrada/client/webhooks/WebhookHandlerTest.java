package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.model.Cardholder;
import co.astrada.client.model.Transaction;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Typed webhook dispatch (C12), the test signer, payload errors that name the field (C11), the
 * timestamp and cardholder getters (E18), and every sample payload of the public Event Types page
 * (D8; src/test/resources/docs/event-types.md is api-spec's reference/event-types.md).
 */
class WebhookHandlerTest {
    // A stand-in secret built at run time (the same value as the Python SDK's tests), so no
    // secret-shaped literal sits in the source.
    private static final String SECRET = "whsec_" + java.util.Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    static String resource(String path) throws Exception {
        try (InputStream in = WebhookHandlerTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static JsonObject recordedTransaction() throws Exception {
        return JsonParser.parseString(resource("/recorded/GET_transactions_id.200.json")).getAsJsonObject()
                .getAsJsonObject("body");
    }

    static Map<String, String> signed(String type, String body) {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
        headers.put("webhook-event-type", type);
        return headers;
    }

    @Test
    void theTestSignerSignsAsAstradaDoes() throws Exception {
        String body = "{\"id\":\"x\"}";
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body, "msg_1", 1_700_000_000L);
        new WebhookVerifier(SECRET).verify(body, headers, 1_700_000_000L);
        assertEquals("msg_1", headers.get("webhook-id"));
        assertTrue(headers.get("webhook-signature").startsWith("v1,"));
        assertThrows(WebhookVerifier.WebhookVerificationException.class,
                () -> new WebhookVerifier(SECRET).verify(body + " ", headers, 1_700_000_000L));
    }

    @Test
    void eachEventTypeReachesItsListenerTyped() throws Exception {
        AtomicReference<Transaction> got = new AtomicReference<>();
        AtomicReference<WebhookEvent> delivery = new AtomicReference<>();
        WebhookHandler webhooks = new WebhookHandler(SECRET)
                .on(EventType.TRANSACTION_CREATED, (transaction, event) -> {
                    got.set(transaction);
                    delivery.set(event);
                })
                .on(EventType.TRANSACTION_UPDATED, (transaction, event) -> {
                    throw new AssertionError("wrong listener");
                });
        String body = recordedTransaction().toString();
        Map<String, String> headers = signed("transaction.created", body);

        assertTrue(webhooks.handle(body, headers));

        assertEquals(recordedTransaction().get("id").getAsString(), got.get().getId().toString());
        assertEquals(Instant.ofEpochSecond(Long.parseLong(headers.get("webhook-timestamp"))), delivery.get().getTimestamp());
        String bankLink = "{\"bankLinkId\":\"link-1\",\"bankAccounts\":[]}";
        assertFalse(webhooks.handle(bankLink, signed("banklink.completed", bankLink)), "no listener for that type");
        assertThrows(WebhookVerifier.WebhookVerificationException.class,
                () -> webhooks.handle(body, signed("transaction.created", body + "x")));
    }

    // The webhook-event-type header is not signed: a signed body sent again under another type is refused.
    @Test
    void aBodyUnderAnotherEventTypeIsRefused() throws Exception {
        AtomicReference<Object> got = new AtomicReference<>();
        WebhookHandler webhooks = new WebhookHandler(SECRET)
                .on(EventType.CARDHOLDER_UPDATED, (cardholder, event) -> got.set(cardholder))
                .on(EventType.BANK_TRANSACTION_DELETED, (json, event) -> got.set(json));
        String transaction = recordedTransaction().toString();
        WebhookVerifier.WebhookEventTypeMismatchException e = assertThrows(
                WebhookVerifier.WebhookEventTypeMismatchException.class,
                () -> webhooks.handle(transaction, signed("cardholder.updated", transaction)));
        assertEquals("cardholder.updated", e.getType());
        assertNull(e.getBodyType(), "a shape mismatch has no body type");
        assertThrows(WebhookVerifier.WebhookEventTypeMismatchException.class,
                () -> webhooks.handle(transaction, signed("banktransaction.deleted", transaction)));
        assertNull(got.get(), "no listener ran");
    }

    // The shape check never refuses a genuine delivery over payload drift: an absolute or prefixed
    // self href, or a field the API adds, still fits.
    @Test
    void theShapeCheckToleratesDrift() throws Exception {
        AtomicReference<Object> got = new AtomicReference<>();
        WebhookHandler webhooks = new WebhookHandler(SECRET)
                .on(EventType.TRANSACTION_CREATED, (t, e) -> got.set(t))
                .on(EventType.CARDHOLDER_UPDATED, (c, e) -> got.set(c))
                .on(EventType.BANK_ACCOUNT_STATE_CHANGED, (j, e) -> got.set(j))
                .on(EventType.TRANSACTION_MATCH_DELETED, (j, e) -> got.set(j));
        for (String href : new String[] {"https://api.astrada.co/transactions/t-1", "/v1/transactions/t-1",
                "https://api.sandbox.astrada.co/v2/transactions/t-1/"}) {
            JsonObject body = recordedTransaction();
            body.getAsJsonObject("_links").getAsJsonObject("self").addProperty("href", href);
            String text = body.toString();
            got.set(null);
            assertTrue(webhooks.handle(text, signed("transaction.created", text)), href);
            assertNotNull(got.get(), href);
        }
        String cardholder = "{\"_links\":{\"self\":{\"href\":\"https://api.astrada.co/cards/c-1/cardholder\"}},"
                + "\"cardId\":\"" + java.util.UUID.randomUUID() + "\"}";
        assertTrue(webhooks.handle(cardholder, signed("cardholder.updated", cardholder)));
        // Extra fields never fail the check.
        String state = "{\"bankAccountId\":\"b-1\",\"state\":\"active\",\"previousState\":\"auth_required\","
                + "\"_links\":{\"self\":{\"href\":\"/bank-accounts/b-1\"}},\"newField\":1}";
        assertTrue(webhooks.handle(state, signed("bankaccount.state_changed", state)));
        String matchDeleted = "{\"matchId\":\"m-1\",\"bankTransactionId\":\"b-1\",\"cardTransactionId\":\"c-1\","
                + "\"reason\":\"bank_transaction_retired\",\"matches\":[]}";
        assertTrue(webhooks.handle(matchDeleted, signed("transaction.match.deleted", matchDeleted)));
    }

    // When the signed body has eventType, dispatch follows it, and a header that disagrees is refused.
    @Test
    void theSignedBodysEventTypeDecides() throws Exception {
        AtomicReference<String> got = new AtomicReference<>();
        WebhookHandler webhooks = new WebhookHandler(SECRET)
                .on(EventType.TRANSACTION_CREATED, (t, event) -> got.set("created " + event.getType()))
                .on(EventType.TRANSACTION_UPDATED, (t, event) -> got.set("updated " + event.getType()))
                .otherwise((event, same) -> got.set("other " + event.getType()));
        JsonObject body = recordedTransaction();
        body.addProperty("eventType", "transaction.updated");
        String text = body.toString();

        assertTrue(webhooks.handle(text, signed("transaction.updated", text)));
        assertEquals("updated transaction.updated", got.get());

        // No header: the body's type is used.
        Map<String, String> noType = WebhookTestSigner.sign(SECRET, text);
        assertTrue(webhooks.handle(text, noType));
        assertEquals("updated transaction.updated", got.get());

        // A header that disagrees, even a sibling type of the same shape, is refused.
        got.set(null);
        WebhookVerifier.WebhookEventTypeMismatchException e = assertThrows(
                WebhookVerifier.WebhookEventTypeMismatchException.class,
                () -> webhooks.handle(text, signed("transaction.created", text)));
        assertEquals("transaction.created", e.getType());
        assertEquals("transaction.updated", e.getBodyType());
        assertNull(got.get());

        // A type this SDK does not know yet, named by the body, goes to the fallback with no shape check.
        String future = "{\"eventType\":\"future.event\",\"a\":1}";
        assertTrue(webhooks.handle(future, signed("future.event", future)));
        assertEquals("other future.event", got.get());
    }

    @Test
    void anUnknownEventTypeGoesToTheFallback() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        WebhookHandler webhooks = new WebhookHandler(SECRET).otherwise((event, same) -> seen.set(event.getType()));
        assertTrue(webhooks.handle("{\"a\":1}", signed("future.event", "{\"a\":1}")));
        assertEquals("future.event", seen.get());
        assertEquals(JsonObject.class, EventType.of("future.event").getDataType());
    }

    // E18: getCardholder for cardholder.updated.
    @Test
    void cardholderUpdatedReadsAsACardholder() throws Exception {
        String body = samples().stream().filter(s -> "cardholder.updated".equals(s.event) && s.whole)
                .findFirst().orElseThrow().json;
        WebhookEvent event = WebhookEvent.parseStored("msg_1", "cardholder.updated", body);
        Cardholder cardholder = event.getCardholder();
        assertNotNull(cardholder);
        assertEquals("Jane", cardholder.getFirstName());
        assertNull(event.getTransaction());
    }

    // C11 and E18: transactionOccurrenceDate is required and nullable. A null is kept. A body without
    // the key is kept too by default (the field reads as null: losing a webhook is worse than a null);
    // in strict mode it is refused, naming the field.
    @Test
    void transactionOccurrenceDateMayBeNullButNotMissing() throws Exception {
        JsonObject body = recordedTransaction();
        body.add("transactionOccurrenceDate", com.google.gson.JsonNull.INSTANCE);
        WebhookEvent withNull = WebhookEvent.parseStored("msg_1", "transaction.updated", body.toString());
        assertNull(withNull.getTransaction().getTransactionOccurrenceDate());
        assertTrue(withNull.getTransaction().toJson().contains("\"transactionOccurrenceDate\":null"));

        body.remove("transactionOccurrenceDate");
        String missing = body.toString();

        // Default: lenient. The listener runs and the field is null.
        AtomicReference<Transaction> got = new AtomicReference<>();
        WebhookHandler lenient = new WebhookHandler(SECRET).on(EventType.TRANSACTION_UPDATED, (t, e) -> got.set(t));
        assertTrue(lenient.handle(missing, signed("transaction.updated", missing)));
        assertNotNull(got.get());
        assertNull(got.get().getTransactionOccurrenceDate());
        assertNotNull(WebhookEvent.parseStored("msg_2", "transaction.updated", missing).getTransaction());

        // Strict: refused, with the path.
        WebhookHandler strict = new WebhookHandler(SECRET).strict(true)
                .on(EventType.TRANSACTION_UPDATED, (t, e) -> { throw new AssertionError("must not run"); });
        WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> strict.handle(missing, signed("transaction.updated", missing)));
        assertEquals("transactionOccurrenceDate", e.getFieldPath());
        assertTrue(e.getMessage().contains("transactionOccurrenceDate"), e.getMessage());
    }

    @Test
    void aNestedFieldErrorNamesItsPath() throws Exception {
        JsonObject body = recordedTransaction();
        body.getAsJsonObject("_embedded").getAsJsonObject("cardSubscription").remove("cardId");
        String text = body.toString();
        WebhookHandler strict = new WebhookHandler(SECRET).strict(true).on(EventType.TRANSACTION_CREATED, (t, e) -> { });
        WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> strict.handle(text, signed("transaction.created", text)));
        assertEquals("_embedded.cardSubscription.cardId", e.getFieldPath());
        // A value of the wrong type is refused in either mode, with its path.
        body.getAsJsonObject("_embedded").getAsJsonObject("cardSubscription").add("cardId", new JsonObject());
        WebhookEvent wrongType = WebhookEvent.parseStored("msg_1", "transaction.created", body.toString());
        WebhookEvent.WebhookPayloadException typed =
                assertThrows(WebhookEvent.WebhookPayloadException.class, wrongType::getTransaction);
        assertTrue(typed.getFieldPath().startsWith("_embedded.cardSubscription"), typed.getFieldPath());
    }

    static final class Sample {
        final String event;
        final String heading;
        final boolean whole;
        final String json;

        Sample(String event, String heading, boolean whole, String json) {
            this.event = event;
            this.heading = heading;
            this.whole = whole;
            this.json = json;
        }
    }

    /**
     * Every ```json block of the page (and of the undocumented-events file), with the event of the
     * section it is in. A block directly
     * under an event's own heading is a whole delivery body; a block under a sub-heading is an
     * excerpt the page says is abridged or partial.
     */
    static List<Sample> samples() throws Exception {
        // The page, then the bodies it leaves out on purpose (webhooks/undocumented-events.md).
        String page = resource("/docs/event-types.md") + "\n" + resource("/webhooks/undocumented-events.md");
        List<Sample> out = new ArrayList<>();
        String event = null;
        String sub = null;
        Matcher m = Pattern.compile("(?m)^(## .*|### .*|```json\\n([\\s\\S]*?)\\n```)").matcher(page);
        while (m.find()) {
            String line = m.group(1);
            if (line.startsWith("### ")) {
                sub = line;
            } else if (line.startsWith("## ")) {
                String name = line.substring(3).trim();
                event = name.matches("[a-z_.]+") ? name : null;
                sub = null;
            } else {
                out.add(new Sample(event, sub, event != null && sub == null, m.group(2)));
            }
        }
        return out;
    }

    // D8: every sample on the page reads in this SDK.
    @Test
    void everyDocsSamplePayloadParses() throws Exception {
        List<Sample> samples = samples();
        assertTrue(samples.size() >= 20, "found " + samples.size());
        List<String> failures = new ArrayList<>();
        int whole = 0;
        for (Sample s : samples) {
            try {
                JsonObject json = JsonParser.parseString(s.json).getAsJsonObject();
                if (!s.whole) {
                    continue; // an excerpt: valid JSON is all it promises
                }
                whole++;
                EventType<?> type = EventType.of(s.event);
                assertTrue(EventType.values().contains(type), "an event type the SDK does not list: " + s.event);
                // The sample fits its own type and no type of another resource (the header is not signed).
                assertTrue(type.fits(json), s.event + " does not fit its own shape");
                String family = s.event.substring(0, s.event.lastIndexOf('.'));
                for (EventType<?> other : EventType.values()) {
                    String otherFamily = other.getName().substring(0, other.getName().lastIndexOf('.'));
                    if (!otherFamily.equals(family)) {
                        assertFalse(other.fits(json), s.event + " sample also fits " + other.getName());
                    }
                }
                AtomicReference<Object> got = new AtomicReference<>();
                WebhookHandler handler = new WebhookHandler(SECRET).on(type, (data, event) -> got.set(data));
                handler.handle(s.json, signed(s.event, s.json));
                assertTrue(type.getDataType().isInstance(got.get()));
                // Typed bodies come back value for value (no field dropped).
                if (type.getDataType() != JsonObject.class) {
                    JsonObject written = co.astrada.client.JSON.getGson().toJsonTree(got.get()).getAsJsonObject();
                    for (String key : json.keySet()) {
                        assertTrue(written.has(key), s.event + ": " + key + " dropped");
                    }
                }
            } catch (Throwable e) {
                failures.add(s.event + " " + (s.heading == null ? "" : s.heading) + ": " + e.getMessage());
            }
        }
        assertEquals(List.of(), failures);
        assertTrue(whole >= 15, "whole bodies: " + whole);
    }
}
