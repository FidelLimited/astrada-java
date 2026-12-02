package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Which event types EventType.fits can tell apart, over every whole body sample on the public Event
 * types page. The bank, match and enrichment events are recognised by the fields each one requires,
 * so a sibling's body (a banktransaction.deleted body under a banktransaction.created header) does
 * not fit. The only pairs that cannot be told apart are a resource's .created and .updated, which
 * share one body; this pins that list, so a new overlap fails here.
 */
class EventTypeSiblingsTest {
    private static final Set<Set<String>> SAME_BODY = new HashSet<>(Arrays.asList(
            new TreeSet<>(Arrays.asList("transaction.created", "transaction.updated")),
            new TreeSet<>(Arrays.asList("cardsubscription.created", "cardsubscription.updated"))));

    private static final String SECRET = "whsec_" + java.util.Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    @Test
    void aBodyFitsOnlyItsOwnTypeOrItsSameBodySibling() throws Exception {
        for (WebhookHandlerTest.Sample sample : WebhookHandlerTest.samples()) {
            if (sample.event == null || !sample.whole) {
                continue;
            }
            JsonElement body = JsonParser.parseString(sample.json);
            // Every documented body fits its own type: if a created sample gains deletedAt or a
            // top-level reason, the deleted-sibling rules in EventType must change, and this fails.
            assertTrue(EventType.of(sample.event).fits(body.getAsJsonObject()), sample.event + " sample");
            for (EventType<?> type : EventType.values()) {
                if (type.getName().equals(sample.event)) {
                    continue;
                }
                boolean sameBody = SAME_BODY.contains(new TreeSet<>(Arrays.asList(sample.event, type.getName())));
                assertEquals(sameBody, type.fits(body.getAsJsonObject()),
                        "a " + sample.event + " body under a " + type.getName() + " header");
            }
        }
    }

    @Test
    void aSiblingBodyIsRefused() throws Exception {
        String[][] pairs = {
            {"banktransaction.deleted", "banktransaction.created"},
            {"banktransaction.created", "banktransaction.deleted"},
            {"transaction.match.deleted", "transaction.match.created"},
            {"transaction.match.created", "transaction.match.deleted"},
            {"bankaccount.state_changed", "banklink.completed"},
        };
        WebhookHandler handler = new WebhookHandler(SECRET).otherwise((event, same) -> {
            throw new AssertionError("must not dispatch " + event.getType());
        });
        for (String[] pair : pairs) {
            // Without its eventType, so the body's shape is what refuses it (not the signed type).
            String body = sampleOf(pair[0]);
            Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
            headers.put("webhook-event-type", pair[1]);
            WebhookVerifier.WebhookEventTypeMismatchException e = assertThrows(
                    WebhookVerifier.WebhookEventTypeMismatchException.class, () -> handler.handle(body, headers),
                    pair[0] + " body under " + pair[1]);
            assertEquals(pair[1], e.getType());
        }
    }

    @Test
    void aDeletedBodyThatStillCarriesTheCreatedFieldsIsRefusedUnderCreated() throws Exception {
        WebhookHandler handler = new WebhookHandler(SECRET).otherwise((event, same) -> {
            throw new AssertionError("must not dispatch " + event.getType());
        });
        // A banktransaction.deleted body with amount (and the rest of a created body) still on it.
        JsonObject bankDeleted = JsonParser.parseString(sampleOf("banktransaction.created")).getAsJsonObject();
        bankDeleted.addProperty("deletedAt", "2026-11-30T10:00:00.000Z");
        bankDeleted.addProperty("reason", "removed_by_bank");
        // A transaction.match.deleted body that still carries matches.
        JsonObject matchDeleted = JsonParser.parseString(sampleOf("transaction.match.created")).getAsJsonObject();
        matchDeleted.addProperty("bankTransactionId", "bt_1");
        matchDeleted.addProperty("reason", "unmatched_by_user");
        String[][] cases = {
            {bankDeleted.toString(), "banktransaction.created"},
            {matchDeleted.toString(), "transaction.match.created"},
        };
        for (String[] c : cases) {
            Map<String, String> headers = WebhookTestSigner.sign(SECRET, c[0]);
            headers.put("webhook-event-type", c[1]);
            assertThrows(WebhookVerifier.WebhookEventTypeMismatchException.class, () -> handler.handle(c[0], headers), c[1]);
        }
        // Each still fits its deleted type, and a null deletedAt does not stop a created body.
        assertTrue(EventType.of("banktransaction.deleted").fits(bankDeleted));
        assertTrue(EventType.of("transaction.match.deleted").fits(matchDeleted));
        JsonObject created = JsonParser.parseString(sampleOf("banktransaction.created")).getAsJsonObject();
        created.add("deletedAt", JsonNull.INSTANCE);
        assertTrue(EventType.of("banktransaction.created").fits(created));
        // Likewise a null top-level reason on a created match: banking never sends the key on a created
        // match and always sends a non-null reason on a deletion (webhook.service.ts:331, 351, 439).
        JsonObject match = JsonParser.parseString(sampleOf("transaction.match.created")).getAsJsonObject();
        match.add("reason", JsonNull.INSTANCE);
        assertTrue(EventType.of("transaction.match.created").fits(match), "a null reason counts as absent");
        match.addProperty("reason", "rematch_superseded");
        assertFalse(EventType.of("transaction.match.created").fits(match), "a non-null reason marks a deletion");
    }

    // The documented body without its top-level eventType (api-spec #715 documents one): these
    // checks are about the shape rules, which apply when a body has no eventType of its own.
    private static String sampleOf(String event) throws Exception {
        JsonObject body = JsonParser.parseString(WebhookHandlerTest.samples().stream()
                .filter(s -> event.equals(s.event) && s.whole).findFirst().orElseThrow().json).getAsJsonObject();
        body.remove("eventType");
        return body.toString();
    }

    // A transaction.match.deleted body as banking sends it (matchId, bankTransactionId and a
    // non-null reason, no matches) is refused under a transaction.match.created header, and so is
    // the same body without bankTransactionId: a created match needs matches and no non-null reason.
    @Test
    void aDeletedShapedMatchBodyWithAReasonIsRefusedAsCreated() throws Exception {
        WebhookHandler handler = new WebhookHandler(SECRET).otherwise((event, same) -> {
            throw new AssertionError("must not dispatch " + event.getType());
        });
        JsonObject deleted = JsonParser.parseString(sampleOf("transaction.match.deleted")).getAsJsonObject();
        assertTrue(deleted.has("matchId") && deleted.get("reason").isJsonPrimitive());
        JsonObject noBankTransaction = deleted.deepCopy();
        noBankTransaction.remove("bankTransactionId");
        for (JsonObject body : Arrays.asList(deleted, noBankTransaction)) {
            assertFalse(EventType.of("transaction.match.created").fits(body), body.toString());
            Map<String, String> headers = WebhookTestSigner.sign(SECRET, body.toString());
            headers.put("webhook-event-type", "transaction.match.created");
            WebhookVerifier.WebhookEventTypeMismatchException e = assertThrows(
                    WebhookVerifier.WebhookEventTypeMismatchException.class,
                    () -> handler.handle(body.toString(), headers), body.toString());
            assertEquals("transaction.match.created", e.getType());
        }
    }

    @Test
    void aMatchDeletedBodyNeedsMatchIdBankTransactionIdAndReason() throws Exception {
        EventType<?> deleted = EventType.of("transaction.match.deleted");
        JsonObject sample = JsonParser.parseString(sampleOf("transaction.match.deleted")).getAsJsonObject();
        assertTrue(deleted.fits(sample), "the documented sample");
        for (String field : Arrays.asList("matchId", "bankTransactionId", "reason")) {
            JsonObject missing = sample.deepCopy();
            missing.remove(field);
            assertFalse(deleted.fits(missing), "without " + field);
        }
    }

    @Test
    void bankTransactionBodiesWithoutBankAccountIdStillFit() throws Exception {
        // service-banking leaves bankAccountId out of both bank transaction events when neither of its
        // sources has one (webhook.service.ts:191-192 and 280-281); neither rule may require it.
        JsonObject created = JsonParser.parseString(sampleOf("banktransaction.created")).getAsJsonObject();
        created.remove("bankAccountId");
        assertTrue(EventType.of("banktransaction.created").fits(created));
        assertFalse(EventType.of("banktransaction.deleted").fits(created));
        JsonObject deleted = JsonParser.parseString(sampleOf("banktransaction.deleted")).getAsJsonObject();
        deleted.remove("bankAccountId");
        assertTrue(EventType.of("banktransaction.deleted").fits(deleted));
        assertFalse(EventType.of("banktransaction.created").fits(deleted));
        // Through handle too.
        String text = created.toString();
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, text);
        headers.put("webhook-event-type", "banktransaction.created");
        assertTrue(new WebhookHandler(SECRET).on(EventType.BANK_TRANSACTION_CREATED, (json, e) -> { })
                .handle(text, headers));
    }

    @Test
    void aNullValueCountsAsPresentForTheBankAndMatchRules() throws Exception {
        // Key presence, the same in all three SDKs: bankaccount.state_changed with previousState null fits.
        JsonObject state = JsonParser.parseString(sampleOf("bankaccount.state_changed")).getAsJsonObject();
        state.add("previousState", JsonNull.INSTANCE);
        assertTrue(EventType.of("bankaccount.state_changed").fits(state));
    }
}
