package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.JSON;
import co.astrada.client.model.BankAccountState;
import co.astrada.client.model.BankAccountStateChangedWebhookPayload;
import co.astrada.client.model.BankLinkCompletedWebhookPayload;
import co.astrada.client.model.BankLinkCompletedWebhookPayloadBankAccount;
import co.astrada.client.model.BankLinkCompletedWebhookPayloadBankAccountCard;
import co.astrada.client.model.BankTransactionCreatedWebhookPayload;
import co.astrada.client.model.BankTransactionDeletedWebhookPayload;
import co.astrada.client.model.MerchantEnrichmentWebhookPayload;
import co.astrada.client.model.NetworkBulkFeedState;
import co.astrada.client.model.NetworkBulkFeedType;
import co.astrada.client.model.NetworkBulkFeedWebhookPayload;
import co.astrada.client.model.NetworkCode;
import co.astrada.client.model.TransactionMatchCreatedWebhookPayload;
import co.astrada.client.model.TransactionMatchDeletedWebhookPayload;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * The _TYPED constants read the bank, match, bulk feed and enrichment bodies as their models
 * (api-spec #743), over the samples on the public Event types page; the deprecated JsonObject
 * constants of the same names keep working as before.
 */
class TypedWebhookEventTest {
    private static final String SECRET = "whsec_" + Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    @SuppressWarnings("deprecation")
    private static final List<EventType<?>[]> PAIRS = Arrays.asList(
            new EventType<?>[] {EventType.BANK_LINK_COMPLETED_TYPED, EventType.BANK_LINK_COMPLETED},
            new EventType<?>[] {EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED, EventType.BANK_ACCOUNT_STATE_CHANGED},
            new EventType<?>[] {EventType.BANK_TRANSACTION_CREATED_TYPED, EventType.BANK_TRANSACTION_CREATED},
            new EventType<?>[] {EventType.BANK_TRANSACTION_DELETED_TYPED, EventType.BANK_TRANSACTION_DELETED},
            new EventType<?>[] {EventType.TRANSACTION_MATCH_CREATED_TYPED, EventType.TRANSACTION_MATCH_CREATED},
            new EventType<?>[] {EventType.TRANSACTION_MATCH_DELETED_TYPED, EventType.TRANSACTION_MATCH_DELETED},
            new EventType<?>[] {EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                EventType.NETWORK_BULK_FEED_STATE_CHANGED},
            new EventType<?>[] {EventType.ENRICHMENT_MERCHANT_CREATED_TYPED, EventType.ENRICHMENT_MERCHANT_CREATED});

    /** Every whole body sample of {@code event} on the page, as sent (with its eventType). */
    private static List<String> samplesOf(String event) throws Exception {
        List<String> out = new ArrayList<>();
        for (WebhookHandlerTest.Sample s : WebhookHandlerTest.samples()) {
            if (event.equals(s.event) && s.whole) {
                out.add(s.json);
            }
        }
        assertFalse(out.isEmpty(), "no sample of " + event);
        return out;
    }

    /** The sample without its top-level eventType, so only the header and the body's shape name the type. */
    private static String withoutEventType(String json) {
        JsonObject body = JsonParser.parseString(json).getAsJsonObject();
        body.remove("eventType");
        return body.toString();
    }

    private static Map<String, String> signed(String type, String body) {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
        if (type != null) {
            headers.put("webhook-event-type", type);
        }
        return headers;
    }

    /** Hands {@code body} to a handler with only {@code type}'s listener and returns what it received. */
    private static <T> T handle(EventType<T> type, String header, String body, boolean strict) throws Exception {
        AtomicReference<T> got = new AtomicReference<>();
        AtomicReference<WebhookEvent> delivery = new AtomicReference<>();
        WebhookHandler handler = new WebhookHandler(SECRET).strict(strict).on(type, (data, event) -> {
            got.set(data);
            delivery.set(event);
        });
        assertTrue(handler.handle(body, signed(header, body)), type + " listener did not run");
        assertEquals(type.getName(), delivery.get().getType());
        return got.get();
    }

    @Test
    void eachTypedConstantHasTheNameAndShapeOfItsDeprecatedOne() throws Exception {
        for (EventType<?>[] pair : PAIRS) {
            EventType<?> typed = pair[0];
            EventType<?> old = pair[1];
            assertEquals(old.getName(), typed.getName());
            assertEquals(old, typed);
            assertEquals(old.hashCode(), typed.hashCode());
            assertEquals(JsonObject.class, old.getDataType());
            assertTrue(typed.getDataType().getSimpleName().endsWith("WebhookPayload"), typed.getDataType().getName());
            // EventType.of and values() keep returning the deprecated constant, so code reading it as
            // JsonObject is unchanged.
            assertSame(old, EventType.of(typed.getName()));
            assertTrue(EventType.values().stream().anyMatch(t -> t == old));
            assertFalse(EventType.values().stream().anyMatch(t -> t == typed));
            for (String json : samplesOf(typed.getName())) {
                JsonObject body = JsonParser.parseString(withoutEventType(json)).getAsJsonObject();
                assertEquals(old.fits(body), typed.fits(body), typed.getName());
                assertTrue(typed.fits(body), typed.getName() + " sample does not fit");
            }
        }
    }

    // Detection: with the header only (the shape check), with the body's eventType only, and with
    // both, every sample reaches the typed listener as its model, also in strict mode.
    @Test
    void everySampleReachesTheTypedListenerAsItsModel() throws Exception {
        List<String> failures = new ArrayList<>();
        int checked = 0;
        for (EventType<?>[] pair : PAIRS) {
            EventType<?> typed = pair[0];
            for (String json : samplesOf(typed.getName())) {
                String bare = withoutEventType(json);
                String[][] deliveries = {{typed.getName(), bare}, {null, json}, {typed.getName(), json}};
                for (String[] d : deliveries) {
                    if (d[0] == null && !JsonParser.parseString(json).getAsJsonObject().has("eventType")) {
                        continue; // a sample without eventType (transaction.match.deleted) needs the header
                    }
                    for (boolean strict : new boolean[] {false, true}) {
                        try {
                            Object data = handle(typed, d[0], d[1], strict);
                            assertTrue(typed.getDataType().isInstance(data), typed + " read as " + data);
                            // Value for value: no field of the body is dropped.
                            JsonObject written = JSON.getGson().toJsonTree(data).getAsJsonObject();
                            for (String key : JsonParser.parseString(d[1]).getAsJsonObject().keySet()) {
                                assertTrue(written.has(key), key + " dropped");
                            }
                            checked++;
                        } catch (Throwable e) {
                            failures.add(typed + (d[0] == null ? " (no header)" : "") + (strict ? " strict" : "")
                                    + ": " + e);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
        assertTrue(checked >= 8 * 4, "checked " + checked);
    }

    @Test
    void bankLinkCompletedReadsAsItsModel() throws Exception {
        BankLinkCompletedWebhookPayload link = handle(EventType.BANK_LINK_COMPLETED_TYPED, "banklink.completed",
                withoutEventType(samplesOf("banklink.completed").get(0)), true);
        assertEquals("enrollment_amex_7f2c", link.getBankLinkId());
        assertEquals(1, link.getBankAccounts().size());
        BankLinkCompletedWebhookPayloadBankAccount account = link.getBankAccounts().get(0);
        assertEquals(UUID.fromString("059d5e6a-cfb1-46e6-ab84-6586582b6b58"), account.getId());
        assertEquals("1005", account.getMask());
        assertEquals("credit", account.getType());
        assertEquals(List.of(UUID.fromString("9e107d9d-372b-4d1a-9f4a-654321abcdef")), account.getCardIds());
        BankLinkCompletedWebhookPayloadBankAccountCard card = account.getCards().get(0);
        assertEquals(UUID.fromString("1b671a64-40d5-491e-99b0-da01ff1f3341"), card.getSubscriptionId());
        assertEquals("1005", card.getLast4digits());
        assertEquals("amex", card.getNetwork());
        assertEquals("bank-feed", card.getEnrollmentTypeRawValue());
    }

    @Test
    void bankAccountStateChangedReadsAsItsModel() throws Exception {
        BankAccountStateChangedWebhookPayload account = handle(EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED,
                "bankaccount.state_changed", withoutEventType(samplesOf("bankaccount.state_changed").get(0)), true);
        assertEquals(UUID.fromString("3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c"), account.getBankAccountId());
        assertEquals(BankAccountState.AUTH_REQUIRED, account.state());
        assertEquals("active", account.getPreviousState());
        assertEquals("consent_expiring", account.getReason());
        assertEquals(OffsetDateTime.parse("2026-07-09T00:00:00.000Z"), account.getExpiresAt());

        // The README's test body: reason and expiresAt are null on a recovery.
        String recovered = "{\"bankAccountId\":\"3a8f2c1d-5e7b-4d9a-b6c8-9f0e1d2a3b4c\",\"state\":\"active\","
                + "\"previousState\":\"auth_required\",\"reason\":null,\"expiresAt\":null}";
        BankAccountStateChangedWebhookPayload back =
                handle(EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED, "bankaccount.state_changed", recovered, true);
        assertEquals("active", String.valueOf(back.getState()));
        assertNull(back.getReason());
        assertNull(back.getExpiresAt());
    }

    @Test
    void networkBulkFeedStateChangedReadsAsItsModel() throws Exception {
        List<String> samples = samplesOf("networkbulkfeed.statechanged");
        assertEquals(3, samples.size());
        NetworkBulkFeedWebhookPayload active = handle(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                "networkbulkfeed.statechanged", withoutEventType(samples.get(0)), true);
        assertEquals(UUID.fromString("884820d4-1b11-4dfd-ab83-988f754712da"), active.getId());
        assertEquals("/network-bulk-feeds/884820d4-1b11-4dfd-ab83-988f754712da",
                active.getLinks().getSelf().getHref());
        assertEquals(NetworkCode.MASTERCARD, active.network());
        assertEquals(NetworkBulkFeedType.SMARTDATA, active.type());
        assertEquals(NetworkBulkFeedState.SUBMITTED, active.oldState());
        assertEquals(NetworkBulkFeedState.ACTIVE, active.newState());
        assertNull(active.getErrorReason());
        assertNull(active.getExpectedCardCount());

        NetworkBulkFeedWebhookPayload failed = handle(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                "networkbulkfeed.statechanged", withoutEventType(samples.get(1)), true);
        assertEquals(NetworkBulkFeedState.FAILED, failed.newState());
        assertTrue(failed.getErrorReason().startsWith("A bad request error occurred"));

        NetworkBulkFeedWebhookPayload counted = handle(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                "networkbulkfeed.statechanged", withoutEventType(samples.get(2)), true);
        assertEquals(Integer.valueOf(5000), counted.getExpectedCardCount());

        // A Visa feed still finding its rail has a null type.
        JsonObject discovering = JsonParser.parseString(withoutEventType(samples.get(0))).getAsJsonObject();
        discovering.add("type", JsonNull.INSTANCE);
        NetworkBulkFeedWebhookPayload noRail = handle(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                "networkbulkfeed.statechanged", discovering.toString(), true);
        assertNull(noRail.getType());

        // A delivery from before late September 2026 may have no type at all, for example when it is resent.
        JsonObject older = JsonParser.parseString(withoutEventType(samples.get(0))).getAsJsonObject();
        older.remove("type");
        NetworkBulkFeedWebhookPayload noType = handle(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED,
                "networkbulkfeed.statechanged", older.toString(), true);
        assertNull(noType.getType());
    }

    @Test
    void enrichmentMerchantCreatedReadsAsItsModel() throws Exception {
        MerchantEnrichmentWebhookPayload enrichment = handle(EventType.ENRICHMENT_MERCHANT_CREATED_TYPED,
                "enrichment.merchant.created", withoutEventType(samplesOf("enrichment.merchant.created").get(0)), true);
        assertEquals(UUID.fromString("6fb8303a-3a91-41d1-a56d-5056cc7e84a9"), enrichment.getId());
        assertEquals("Amazon", enrichment.getMerchant().getName());
        assertEquals("Online Marketplace", enrichment.getMerchant().getCategory());
        assertEquals("New York", enrichment.getLocation().getCity());
        assertEquals("10001", enrichment.getLocation().getPostalCode());
        assertEquals("/transaction-messages/884820d4-1b11-4dfd-ab83-988f754712da",
                enrichment.getLinks().getMessage().getHref());
        assertEquals("Amazon", enrichment.getLinks().getMerchant().getTitle());
        assertEquals("image/png", enrichment.getLinks().getMerchantLogo().getType());
    }

    @Test
    void bankTransactionAndMatchEventsReadAsTheirModels() throws Exception {
        BankTransactionCreatedWebhookPayload created = handle(EventType.BANK_TRANSACTION_CREATED_TYPED,
                "banktransaction.created", withoutEventType(samplesOf("banktransaction.created").get(0)), true);
        assertEquals(UUID.fromString("7f2a9c4e-3b1d-4e8f-a5c7-6d0e2f9b8a3c"), created.getId());
        assertEquals(0, new BigDecimal("42.5").compareTo(created.getAmount()));
        assertEquals("debit", created.getTransactionTypeRawValue());

        BankTransactionDeletedWebhookPayload deleted = handle(EventType.BANK_TRANSACTION_DELETED_TYPED,
                "banktransaction.deleted", withoutEventType(samplesOf("banktransaction.deleted").get(0)), true);
        assertEquals(created.getId(), deleted.getId());
        assertEquals("provider_removed", deleted.getReasonRawValue());

        TransactionMatchCreatedWebhookPayload match = handle(EventType.TRANSACTION_MATCH_CREATED_TYPED,
                "transaction.match.created", withoutEventType(samplesOf("transaction.match.created").get(0)), true);
        assertEquals(UUID.fromString("b1c2d3e4-f5a6-7b8c-9d0e-1f2a3b4c5d6e"), match.getMatchId());
        assertEquals(3, match.getReasons().size());
        assertEquals(1, match.getMatches().size());
        assertNotNull(match.getCardTransaction());

        TransactionMatchDeletedWebhookPayload unmatched = handle(EventType.TRANSACTION_MATCH_DELETED_TYPED,
                "transaction.match.deleted", withoutEventType(samplesOf("transaction.match.deleted").get(0)), true);
        assertEquals(match.getMatchId(), unmatched.getMatchId());
        assertEquals("rematch_superseded", unmatched.getReasonRawValue());
    }

    // The typed constants keep the shape checks: a sibling's body under a typed listener's header is refused.
    @Test
    void aSiblingBodyIsRefusedUnderATypedListener() throws Exception {
        String[][] pairs = {
            {"bankaccount.state_changed", "banklink.completed"},
            {"banklink.completed", "bankaccount.state_changed"},
            {"enrichment.merchant.created", "networkbulkfeed.statechanged"},
            {"networkbulkfeed.statechanged", "enrichment.merchant.created"},
        };
        WebhookHandler handler = new WebhookHandler(SECRET)
                .on(EventType.BANK_LINK_COMPLETED_TYPED, (d, e) -> { throw new AssertionError("dispatched"); })
                .on(EventType.BANK_ACCOUNT_STATE_CHANGED_TYPED, (d, e) -> { throw new AssertionError("dispatched"); })
                .on(EventType.NETWORK_BULK_FEED_STATE_CHANGED_TYPED, (d, e) -> { throw new AssertionError("dispatched"); })
                .on(EventType.ENRICHMENT_MERCHANT_CREATED_TYPED, (d, e) -> { throw new AssertionError("dispatched"); });
        for (String[] pair : pairs) {
            String body = withoutEventType(samplesOf(pair[0]).get(0));
            WebhookVerifier.WebhookEventTypeMismatchException e = assertThrows(
                    WebhookVerifier.WebhookEventTypeMismatchException.class,
                    () -> handler.handle(body, signed(pair[1], body)), pair[0] + " body under " + pair[1]);
            assertEquals(pair[1], e.getType());
        }
    }

    // The deprecated constants still hand the listener a JsonObject, and a typed registration for the
    // same name replaces a deprecated one (and the other way round), as for any second on() call.
    @Test
    @SuppressWarnings("deprecation")
    void theDeprecatedConstantsStillReadAsJsonObject() throws Exception {
        String body = withoutEventType(samplesOf("banklink.completed").get(0));
        JsonObject json = handle(EventType.BANK_LINK_COMPLETED, "banklink.completed", body, false);
        assertEquals("enrollment_amex_7f2c", json.get("bankLinkId").getAsString());

        AtomicReference<Object> got = new AtomicReference<>();
        WebhookHandler handler = new WebhookHandler(SECRET)
                .on(EventType.BANK_LINK_COMPLETED, (j, e) -> got.set(j))
                .on(EventType.BANK_LINK_COMPLETED_TYPED, (link, e) -> got.set(link));
        assertTrue(handler.handle(body, signed("banklink.completed", body)));
        assertTrue(got.get() instanceof BankLinkCompletedWebhookPayload);

        handler.on(EventType.BANK_LINK_COMPLETED, (j, e) -> got.set(j));
        assertTrue(handler.handle(body, signed("banklink.completed", body)));
        assertTrue(got.get() instanceof JsonObject);

        // WebhookEvent.getData reads by the constant it is given.
        WebhookEvent event = new WebhookVerifier(SECRET).verifyAndParse(body, signed("banklink.completed", body));
        assertTrue(event.getData(EventType.BANK_LINK_COMPLETED) instanceof JsonObject);
        assertEquals("enrollment_amex_7f2c", event.getData(EventType.BANK_LINK_COMPLETED_TYPED).getBankLinkId());
    }
}
