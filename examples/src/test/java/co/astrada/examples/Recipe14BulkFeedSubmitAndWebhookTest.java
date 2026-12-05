package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ConflictException;
import co.astrada.client.webhooks.WebhookEvent;
import co.astrada.examples.Recipe14BulkFeedSubmitAndWebhook.FeedResults;
import co.astrada.examples.Recipe14BulkFeedSubmitAndWebhook.Submitted;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Recipe14BulkFeedSubmitAndWebhookTest {
    static final UUID SUBACCOUNT = UUID.fromString(Recipe01ReceiveWebhooksTest.SUBACCOUNT);
    static final UUID FEED = UUID.fromString("00000000-0000-4000-8000-0000000000f1");
    static final JsonObject CONFLICT = MockApi.json("{\"title\":\"Conflict\",\"detail\":\"The network bulk feed already exists\"}");

    static JsonObject feedBody(String state, String type, String errorReason) {
        JsonObject feed = MockApi.json("{\"_links\":{\"self\":{\"href\":\"/network-bulk-feeds/" + FEED + "\"}},"
                + "\"id\":\"" + FEED + "\",\"subaccountId\":\"" + SUBACCOUNT + "\",\"network\":\"VISA\","
                + "\"networkReference\":\"1_123_45_6789\",\"panFormat\":\"encrypted\","
                + "\"createdAt\":\"2026-11-30T10:00:00.000Z\",\"updatedAt\":\"2026-11-30T10:00:00.000Z\"}");
        feed.addProperty("state", state);
        feed.addProperty("type", type);
        if (errorReason != null) {
            feed.addProperty("errorReason", errorReason);
        }
        return feed;
    }

    static JsonObject subs(int index, String state) {
        JsonObject s = MockApi.recorded("GET_card-subscriptions.200.json").getAsJsonObject("_embedded")
                .getAsJsonArray("cardSubscriptions").get(0).getAsJsonObject();
        s.addProperty("id", "00000000-0000-4000-8000-00000000010" + index);
        s.addProperty("state", state);
        s.addProperty("networkBulkFeedId", FEED.toString());
        s.addProperty("enrollmentType", "network-bulk");
        return s;
    }

    @Test
    void submitsOnceAndA409FindsTheExistingFeed() {
        try (MockApi fresh = new MockApi()) {
            fresh.answer("POST", "/network-bulk-feeds", 201, feedBody("submitted", "VCF", null));
            Submitted first = Recipe14BulkFeedSubmitAndWebhook.submitBulkFeed(fresh.client, "VISA", "VCF", "1_123_45_6789", SUBACCOUNT);
            assertTrue(first.created);
            assertEquals("submitted", first.feed.getStateRawValue());
            assertEquals(List.of("login", "POST /network-bulk-feeds"), fresh.calls());
            assertEquals(MockApi.json("{\"network\":\"VISA\",\"type\":\"VCF\",\"networkReference\":\"1_123_45_6789\","
                    + "\"subaccountId\":\"" + SUBACCOUNT + "\"}"), MockApi.json(fresh.apiRequests().get(0).getBodyAsString()));
        }
        try (MockApi again = new MockApi()) {
            again.answer("POST", "/network-bulk-feeds", 409, CONFLICT);
            again.answer("GET", "/network-bulk-feeds", 200, MockApi.page("networkBulkFeeds", List.of(feedBody("active", "VCF", null)), null));
            Submitted second = Recipe14BulkFeedSubmitAndWebhook.submitBulkFeed(again.client, "VISA", "VCF", "1_123_45_6789", SUBACCOUNT);
            assertFalse(second.created);
            assertEquals(FEED, second.feed.getId());
            assertEquals("active", second.feed.getStateRawValue());
            assertEquals(List.of("login", "POST /network-bulk-feeds", "GET /network-bulk-feeds"), again.calls());
            assertEquals("1_123_45_6789", MockApi.query(again.apiRequests().get(1), "networkReference"));
            assertEquals(SUBACCOUNT.toString(), MockApi.query(again.apiRequests().get(1), "subaccountId"));
        }
        try (MockApi elsewhere = new MockApi()) {
            elsewhere.answer("POST", "/network-bulk-feeds", 409, CONFLICT);
            elsewhere.answer("GET", "/network-bulk-feeds", 200, MockApi.page("networkBulkFeeds", new ArrayList<>(), null));
            assertThrows(ConflictException.class, () -> Recipe14BulkFeedSubmitAndWebhook.submitBulkFeed(
                    elsewhere.client, "VISA", "VCF", "1_123_45_6789", SUBACCOUNT));
        }
    }

    @Test
    void theCreateCarriesAnIdempotencyKeyAndA409InFlightIsThrown() {
        try (MockApi fresh = new MockApi()) {
            fresh.answer("POST", "/network-bulk-feeds", 201, feedBody("submitted", "VCF", null));
            Recipe14BulkFeedSubmitAndWebhook.submitBulkFeed(fresh.client, "VISA", "VCF", "1_123_45_6789", SUBACCOUNT);
            String key = fresh.apiRequests().get(0).getHeader("Idempotency-Key");
            assertTrue(key != null && !key.isEmpty(), "the SDK sends a key with the create");
        }
        try (MockApi busy = new MockApi()) {
            busy.answer("POST", "/network-bulk-feeds", 409, MockApi.json("{\"title\":\"Conflict\","
                    + "\"detail\":\"A request with this Idempotency-Key is still in progress.\","
                    + "\"code\":\"IDEMPOTENCY_KEY_IN_FLIGHT\"}"));
            ConflictException thrown = assertThrows(ConflictException.class, () -> Recipe14BulkFeedSubmitAndWebhook.submitBulkFeed(
                    busy.client, "VISA", "VCF", "1_123_45_6789", SUBACCOUNT));
            assertEquals("IDEMPOTENCY_KEY_IN_FLIGHT", thrown.getCode());
            assertEquals(List.of("login", "POST /network-bulk-feeds"), busy.calls());
        }
    }

    @Test
    void recipe1ReceivesTheEventAndTheWorkerStepReadsTheResults() {
        try (MockApi mock = new MockApi()) {
            mock.answer("GET", "/network-bulk-feeds/" + FEED, 200, feedBody("active", "VCF", null));
            mock.answer("GET", "/card-subscriptions", 200, MockApi.page("cardSubscriptions", List.of(subs(0, "active"), subs(1, "active")),
                    "/card-subscriptions?networkBulkFeedId=" + FEED + "&limit=100&offset=2"));
            mock.answer("GET", "/card-subscriptions", "offset", "2", 200, MockApi.page("cardSubscriptions", List.of(subs(2, "pending")), null));
            Recipe01ReceiveWebhooksTest.Stores stores = new Recipe01ReceiveWebhooksTest.Stores();
            // The statechanged body, as the API reference's example has it (ids made up).
            String body = "{\"_links\":{\"self\":{\"href\":\"/network-bulk-feeds/" + FEED + "\"}},\"id\":\"" + FEED + "\","
                    + "\"subaccountId\":\"" + SUBACCOUNT + "\",\"network\":\"VISA\",\"networkReference\":\"1_123_45_6789\","
                    + "\"type\":\"VCF\",\"oldState\":\"submitted\",\"newState\":\"active\","
                    + "\"createdAt\":\"2026-11-30T10:00:00.000Z\",\"updatedAt\":\"2026-12-01T09:00:00.000Z\"}";
            Map<String, String> headers = Recipe01ReceiveWebhooksTest.sign(Recipe01ReceiveWebhooksTest.SECRET, body,
                    "networkbulkfeed.statechanged", "msg_feed", 0);
            assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT.toString(),
                    body.getBytes(StandardCharsets.UTF_8), headers));
            assertEquals(1, stores.queued.size());
            assertEquals(List.of(), mock.calls(), "receiving makes no API call");

            List<Map<String, String>> changes = new ArrayList<>();
            FeedResults results = Recipe14BulkFeedSubmitAndWebhook.onBulkFeedEvent(mock.client, stores.queued.get(0).event,
                    (r, change) -> changes.add(change));
            assertEquals(FEED, results.feedId);
            assertEquals("active", results.state);
            assertEquals("VCF", results.type);
            assertNull(results.errorReason);
            assertEquals(Map.of("active", 2, "pending", 1), results.subscriptionsByState);
            assertEquals(Map.of("oldState", "submitted", "newState", "active"), changes.get(0));
            assertEquals(List.of("login", "GET /network-bulk-feeds/" + FEED, "GET /card-subscriptions", "GET /card-subscriptions"), mock.calls());
            assertEquals(FEED.toString(), MockApi.query(mock.apiRequests().get(1), "networkBulkFeedId"));
            assertEquals("100", MockApi.query(mock.apiRequests().get(1), "limit"));

            // A state sent as JSON null reads as "null", not a crash in the worker step.
            JsonObject nullState = MockApi.json(body);
            nullState.add("oldState", com.google.gson.JsonNull.INSTANCE);
            WebhookEvent withNull = WebhookEvent.parseStored("msg_null_state", "networkbulkfeed.statechanged", nullState.toString());
            List<Map<String, String>> nullChanges = new ArrayList<>();
            Recipe14BulkFeedSubmitAndWebhook.onBulkFeedEvent(mock.client, withNull, (r, change) -> nullChanges.add(change));
            assertEquals(Map.of("oldState", "null", "newState", "active"), nullChanges.get(0));

            // Another event type is not this step's: nothing read.
            WebhookEvent other = WebhookEvent.parseStored("msg_other", "transaction.created",
                    Recipe01ReceiveWebhooksTest.transactionBody(null, null));
            assertNull(Recipe14BulkFeedSubmitAndWebhook.onBulkFeedEvent(mock.client, other, (r, c) -> { }));
            assertEquals(7, mock.calls().size(), "the null-state event read the feed again; the other type read nothing");
        }
    }

    @Test
    void aFailedVisaFeedReadsItsReason() {
        try (MockApi mock = new MockApi()) {
            String reason = "Starter data ingestion failed: invalid RPIC configuration";
            mock.answer("GET", "/network-bulk-feeds/" + FEED, 200, feedBody("failed", null, reason));
            mock.answer("GET", "/card-subscriptions", 200, MockApi.page("cardSubscriptions", new ArrayList<>(), null));
            FeedResults results = Recipe14BulkFeedSubmitAndWebhook.readFeedResults(mock.client, FEED);
            assertEquals("failed", results.state);
            assertNull(results.type);
            assertEquals(reason, results.errorReason);
            assertTrue(results.subscriptionsByState.isEmpty());
            assertEquals(List.of("login", "GET /network-bulk-feeds/" + FEED, "GET /card-subscriptions"), mock.calls());
        }
    }
}
