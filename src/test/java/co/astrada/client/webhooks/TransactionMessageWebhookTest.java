package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.model.TransactionMessage;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * Real transactionmessage.created deliveries (sandbox, 2026-12-01, anonymised: AUTH_REQU and FINL_ADVC,
 * VISA and OPEN_BANKING, with and without bankData) carry no _links. 3.0.2 recognised the event only
 * by its self link and refused every one as a type mismatch. Each must fit transactionmessage.created
 * and nothing else, pass the real verify and handle path, and reach a typed listener, strict too.
 */
class TransactionMessageWebhookTest {
    private static final String SECRET = "whsec_" + java.util.Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    private static String fixture(int n) throws Exception {
        try (InputStream in = TransactionMessageWebhookTest.class.getResourceAsStream(
                "/recorded/webhooks/transactionmessage-created-" + n + ".json")) {
            assertNotNull(in, "fixture " + n);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> signed(String type, String body) {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
        headers.put("webhook-event-type", type);
        return headers;
    }

    @Test
    void everyRealDeliveryFitsOnlyItsOwnType() throws Exception {
        for (int n = 1; n <= 5; n++) {
            JsonObject body = JsonParser.parseString(fixture(n)).getAsJsonObject();
            assertFalse(body.has("_links"), "fixture " + n + " is the real shape, without _links");
            for (EventType<?> type : EventType.values()) {
                assertEquals(type == EventType.TRANSACTION_MESSAGE_CREATED, type.fits(body),
                        "fixture " + n + " under " + type.getName());
            }
        }
    }

    @Test
    void everyRealDeliveryReachesATypedListenerLenientAndStrict() throws Exception {
        for (boolean strict : new boolean[] {false, true}) {
            for (int n = 1; n <= 5; n++) {
                String body = fixture(n);
                JsonObject wire = JsonParser.parseString(body).getAsJsonObject();
                AtomicReference<TransactionMessage> got = new AtomicReference<>();
                WebhookHandler handler = new WebhookHandler(SECRET).strict(strict)
                        .on(EventType.TRANSACTION_MESSAGE_CREATED, (message, event) -> got.set(message))
                        .on(EventType.TRANSACTION_CREATED, (t, e) -> { throw new AssertionError("wrong listener"); });
                assertTrue(handler.handle(body, signed("transactionmessage.created", body)), "fixture " + n);
                TransactionMessage message = got.get();
                assertNotNull(message, "fixture " + n);
                assertEquals(wire.get("id").getAsString(), String.valueOf(message.getId()));
                assertEquals(wire.get("messageType").getAsString(), message.getMessageTypeRawValue());
                assertEquals(wire.get("cardId").getAsString(), String.valueOf(message.getCardId()));
                assertNotNull(message.getDateTime(), "dateTime of fixture " + n);
                assertEquals(wire.get("bankData").isJsonNull(), message.getBankData() == null, "bankData of fixture " + n);
                // Not taken for another type's header.
                assertThrows(WebhookVerifier.WebhookEventTypeMismatchException.class,
                        () -> handler.handle(body, signed("transaction.created", body)));
            }
        }
    }

    @Test
    void aSelfLinkMustStillNameATransactionMessage() throws Exception {
        JsonObject body = JsonParser.parseString(fixture(1)).getAsJsonObject();
        JsonObject self = new JsonObject();
        self.addProperty("href", "/transaction-messages/" + body.get("id").getAsString());
        JsonObject links = new JsonObject();
        links.add("self", self);
        body.add("_links", links);
        assertTrue(EventType.TRANSACTION_MESSAGE_CREATED.fits(body));
        self.addProperty("href", "/transactions/" + body.get("id").getAsString());
        assertFalse(EventType.TRANSACTION_MESSAGE_CREATED.fits(body));
        String text = body.toString();
        assertThrows(WebhookVerifier.WebhookEventTypeMismatchException.class,
                () -> new WebhookHandler(SECRET).handle(text, signed("transactionmessage.created", text)));
        // id and messageType need values; cardId needs only its key (a null cardId still fits).
        for (String field : new String[] {"id", "messageType", "cardId"}) {
            JsonObject missing = JsonParser.parseString(fixture(1)).getAsJsonObject();
            missing.remove(field);
            assertFalse(EventType.TRANSACTION_MESSAGE_CREATED.fits(missing), "without " + field);
        }
        for (String field : new String[] {"id", "messageType"}) {
            JsonObject nulled = JsonParser.parseString(fixture(1)).getAsJsonObject();
            nulled.add(field, com.google.gson.JsonNull.INSTANCE);
            assertFalse(EventType.TRANSACTION_MESSAGE_CREATED.fits(nulled), "null " + field);
        }
        JsonObject nullCard = JsonParser.parseString(fixture(1)).getAsJsonObject();
        nullCard.add("cardId", com.google.gson.JsonNull.INSTANCE);
        assertTrue(EventType.TRANSACTION_MESSAGE_CREATED.fits(nullCard), "a null cardId still fits");
        String nullCardText = nullCard.toString();
        assertTrue(new WebhookHandler(SECRET).on(EventType.TRANSACTION_MESSAGE_CREATED, (m, ev) -> { })
                .handle(nullCardText, signed("transactionmessage.created", nullCardText)));
    }

    @Test
    void strictModeStillChecksEveryOtherField() throws Exception {
        // Strict reading allows only the missing _links: another required field missing still refuses.
        JsonObject body = JsonParser.parseString(fixture(1)).getAsJsonObject();
        body.remove("network");
        String text = body.toString();
        WebhookHandler strict = new WebhookHandler(SECRET).strict(true)
                .on(EventType.TRANSACTION_MESSAGE_CREATED, (m, e) -> { throw new AssertionError("must not run"); });
        WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                () -> strict.handle(text, signed("transactionmessage.created", text)));
        assertEquals("network", e.getFieldPath());
        // And the message read from a body without _links has no links and writes none.
        AtomicReference<TransactionMessage> got = new AtomicReference<>();
        String real = fixture(2);
        new WebhookHandler(SECRET).strict(true).on(EventType.TRANSACTION_MESSAGE_CREATED, (m, ev) -> got.set(m))
                .handle(real, signed("transactionmessage.created", real));
        assertEquals(null, got.get().getLinks());
        assertFalse(got.get().toJson().contains("_links"));
    }

    @Test
    void emptyDateTimesReadAsNullAndStrictRefusesThem() throws Exception {
        // The Mastercard clearing mapper can send "" for dateTime and transmissionDateTime when no
        // settlement or local date exists (service-ingestion-tns clearing-message/mapper.ts:102,120).
        // Lenient (the default) reads "" as null; strict refuses it on a required date-time, naming it.
        JsonObject body = JsonParser.parseString(fixture(3)).getAsJsonObject();
        body.addProperty("dateTime", "");
        body.addProperty("transmissionDateTime", "");
        body.addProperty("createdDateTime", "");
        String text = body.toString();
        AtomicReference<TransactionMessage> got = new AtomicReference<>();
        new WebhookHandler(SECRET).on(EventType.TRANSACTION_MESSAGE_CREATED, (m, e) -> got.set(m))
                .handle(text, signed("transactionmessage.created", text));
        assertEquals(null, got.get().getDateTime());
        assertEquals(null, got.get().getTransmissionDateTime());
        assertEquals(null, got.get().getCreatedDateTime());
        for (String field : new String[] {"dateTime", "transmissionDateTime", "createdDateTime"}) {
            JsonObject one = JsonParser.parseString(fixture(3)).getAsJsonObject();
            one.addProperty(field, "");
            String oneText = one.toString();
            WebhookHandler strict = new WebhookHandler(SECRET).strict(true)
                    .on(EventType.TRANSACTION_MESSAGE_CREATED, (m, e) -> { throw new AssertionError("must not run"); });
            WebhookEvent.WebhookPayloadException e = assertThrows(WebhookEvent.WebhookPayloadException.class,
                    () -> strict.handle(oneText, signed("transactionmessage.created", oneText)), field);
            assertEquals(field, e.getFieldPath());
        }
        // A REST answer too: the shared Gson reads "" as null for every date-time field.
        assertEquals(null, co.astrada.client.JSON.getGson().fromJson("\"\"", java.time.OffsetDateTime.class));
        assertEquals(null, co.astrada.client.JSON.getGson().fromJson("\"\"", co.astrada.client.model.TransactionDateTime.class));
    }

    @Test
    void everyGetterReadsARealDeliveryStrictly() throws Exception {
        // getTransactionMessage() and getData(TransactionMessage.class) read a real delivery (no _links)
        // the same way handle() does, also under strict reading.
        String body = fixture(1);
        WebhookEvent event = new WebhookVerifier(SECRET).verifyAndParse(body, signed("transactionmessage.created", body));
        TransactionMessage viaGetter = co.astrada.client.Strictness.read(true, event::getTransactionMessage);
        TransactionMessage viaClass = co.astrada.client.Strictness.read(true, () -> event.getData(TransactionMessage.class));
        assertNotNull(viaGetter);
        assertNotNull(viaClass);
        assertEquals(viaGetter.getId(), viaClass.getId());
        assertEquals(null, viaGetter.getLinks());
    }

    @Test
    void aMalformedIdIsAPayloadErrorNotAnUncheckedException() throws Exception {
        // parseStored skips the type check, so a stored body's id can be anything; every read of it must
        // end in a WebhookPayloadException, strict or lenient, never a bare Gson exception.
        for (com.google.gson.JsonElement id : new com.google.gson.JsonElement[] {
                com.google.gson.JsonNull.INSTANCE, new JsonObject(), new com.google.gson.JsonArray()}) {
            JsonObject body = JsonParser.parseString(fixture(1)).getAsJsonObject();
            body.add("id", id);
            WebhookEvent event = WebhookEvent.parseStored("msg_1", "transactionmessage.created", body.toString());
            WebhookEvent.WebhookPayloadException strict = assertThrows(WebhookEvent.WebhookPayloadException.class,
                    () -> co.astrada.client.Strictness.read(true, event::getTransactionMessage), "strict, id " + id);
            assertEquals("id", strict.getFieldPath(), "strict, id " + id);
            if (!id.isJsonNull()) {
                assertThrows(WebhookEvent.WebhookPayloadException.class, event::getTransactionMessage, "lenient, id " + id);
            }
        }
    }
}
