package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonElement;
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
            String body = WebhookHandlerTest.samples().stream()
                    .filter(s -> pair[0].equals(s.event) && s.whole).findFirst().orElseThrow().json;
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
        com.google.gson.JsonObject bankDeleted = JsonParser.parseString(sampleOf("banktransaction.created")).getAsJsonObject();
        bankDeleted.addProperty("deletedAt", "2026-11-30T10:00:00.000Z");
        bankDeleted.addProperty("reason", "removed_by_bank");
        // A transaction.match.deleted body that still carries matches.
        com.google.gson.JsonObject matchDeleted = JsonParser.parseString(sampleOf("transaction.match.created")).getAsJsonObject();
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
        assertEquals(true, EventType.of("banktransaction.deleted").fits(bankDeleted));
        assertEquals(true, EventType.of("transaction.match.deleted").fits(matchDeleted));
        com.google.gson.JsonObject created = JsonParser.parseString(sampleOf("banktransaction.created")).getAsJsonObject();
        created.add("deletedAt", com.google.gson.JsonNull.INSTANCE);
        assertEquals(true, EventType.of("banktransaction.created").fits(created));
    }

    private static String sampleOf(String event) throws Exception {
        return WebhookHandlerTest.samples().stream().filter(s -> event.equals(s.event) && s.whole)
                .findFirst().orElseThrow().json;
    }
}
