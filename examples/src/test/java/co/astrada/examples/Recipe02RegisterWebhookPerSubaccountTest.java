package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.examples.Recipe02RegisterWebhookPerSubaccount.EnsureWebhookResult;
import co.astrada.examples.Recipe02RegisterWebhookPerSubaccount.Registration;
import co.astrada.examples.Recipe02RegisterWebhookPerSubaccount.WebhookRegistrations;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Recipe02RegisterWebhookPerSubaccountTest {
    static final UUID SUBACCOUNT = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final String RECEIVER = "https://hooks.northwind.example";
    static final UUID WH_STRAY = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    static final UUID WH_OTHER = UUID.fromString("00000000-0000-4000-8000-0000000000b2");
    static final UUID WH_NEW = UUID.fromString("00000000-0000-4000-8000-0000000000b3");
    static final UUID WH_KEPT = UUID.fromString("00000000-0000-4000-8000-0000000000b4");
    static final List<String> TYPES = Recipe02RegisterWebhookPerSubaccount.EVENT_TYPES;

    static final class Registrations implements WebhookRegistrations {
        final Map<UUID, Registration> saved = new HashMap<>();
        @Override public Registration get(UUID subaccountId) { return saved.get(subaccountId); }
        @Override public void save(UUID subaccountId, Registration registration) { saved.put(subaccountId, registration); }
    }

    /** A webhook as GET /webhooks lists it (the recorded one, with these fields). */
    static JsonObject webhook(UUID id, String url, List<String> eventTypes) {
        JsonObject w = MockApi.recorded("GET_webhooks.200.json").getAsJsonObject("_embedded").getAsJsonArray("items").get(0).getAsJsonObject();
        w.addProperty("id", id.toString());
        w.addProperty("subaccountId", SUBACCOUNT.toString());
        w.addProperty("url", url);
        w.add("eventTypes", MockApi.GSON.toJsonTree(eventTypes));
        w.add("_links", MockApi.json("{\"self\":{\"href\":\"/webhooks/" + id + "\"}}"));
        return w;
    }

    static JsonObject created(UUID id, String url, String secret) {
        JsonObject c = MockApi.recorded("POST_webhooks.201.json");
        c.addProperty("id", id.toString());
        c.addProperty("url", url);
        c.addProperty("subaccountId", SUBACCOUNT.toString());
        c.addProperty("secret", secret);
        return c;
    }

    @Test
    void firstRun() {
        String url = Recipe02RegisterWebhookPerSubaccount.webhookUrlFor(RECEIVER + "/", SUBACCOUNT);
        assertEquals(RECEIVER + "/astrada/webhooks/" + SUBACCOUNT, url);
        try (MockApi mock = new MockApi()) {
            mock.answer("GET", "/webhooks", 200, MockApi.page("items",
                    List.of(webhook(WH_OTHER, "https://other.northwind.example/hook", TYPES)),
                    "/webhooks?subaccountId=" + SUBACCOUNT + "&cursor=page2"));
            mock.answer("GET", "/webhooks", "cursor", "page2", 200, MockApi.page("items",
                    List.of(webhook(WH_STRAY, url, List.of("transaction.created"))), null));
            mock.answer("POST", "/webhooks", 201, created(WH_NEW, url, "whsec_made-up-for-the-test"));
            mock.answer("DELETE", "/webhooks/" + WH_STRAY, 204, null);
            Registrations registrations = new Registrations();

            EnsureWebhookResult result = Recipe02RegisterWebhookPerSubaccount.ensureWebhook(
                    mock.client, registrations, SUBACCOUNT, RECEIVER, TYPES);

            assertEquals(List.of("login", "GET /webhooks", "GET /webhooks", "POST /webhooks", "DELETE /webhooks/" + WH_STRAY), mock.calls());
            List<LoggedRequest> api = mock.apiRequests();
            assertEquals(SUBACCOUNT.toString(), MockApi.query(api.get(0), "subaccountId"));
            assertEquals(SUBACCOUNT.toString(), MockApi.query(api.get(1), "subaccountId"));
            JsonObject sent = MockApi.json(api.get(2).getBodyAsString());
            assertEquals(url, sent.get("url").getAsString());
            assertEquals(SUBACCOUNT.toString(), sent.get("subaccountId").getAsString());
            assertEquals(MockApi.GSON.toJsonTree(TYPES), sent.get("eventTypes"));
            assertTrue(sent.get("enabled").getAsBoolean());
            assertEquals("Northwind Travel receiver", sent.get("description").getAsString());
            assertEquals(WH_NEW, result.webhookId);
            assertTrue(result.created);
            assertFalse(result.updated);
            assertEquals(List.of(WH_STRAY), result.deleted);
            assertEquals(WH_NEW, registrations.saved.get(SUBACCOUNT).webhookId);
            assertEquals("whsec_made-up-for-the-test", registrations.saved.get(SUBACCOUNT).secret);
        }
    }

    @Test
    void rerunChangesNothingAndDriftedTypesAreUpdated() {
        String url = Recipe02RegisterWebhookPerSubaccount.webhookUrlFor(RECEIVER, SUBACCOUNT);
        List<String> reversed = new ArrayList<>(TYPES);
        java.util.Collections.reverse(reversed);
        try (MockApi same = new MockApi()) {
            same.answer("GET", "/webhooks", 200, MockApi.page("items", List.of(webhook(WH_KEPT, url, reversed)), null));
            Registrations registrations = new Registrations();
            registrations.saved.put(SUBACCOUNT, new Registration(WH_KEPT, "whsec_made-up-for-the-test"));
            EnsureWebhookResult unchanged = Recipe02RegisterWebhookPerSubaccount.ensureWebhook(same.client, registrations, SUBACCOUNT, RECEIVER, TYPES);
            assertEquals(List.of("login", "GET /webhooks"), same.calls());
            assertEquals(WH_KEPT, unchanged.webhookId);
            assertFalse(unchanged.created || unchanged.updated);
            assertTrue(unchanged.deleted.isEmpty());
        }
        try (MockApi drifted = new MockApi()) {
            drifted.answer("GET", "/webhooks", 200, MockApi.page("items", List.of(webhook(WH_KEPT, url, List.of("transaction.created"))), null));
            drifted.answer("PATCH", "/webhooks/" + WH_KEPT, 200, webhook(WH_KEPT, url, TYPES));
            Registrations registrations = new Registrations();
            registrations.saved.put(SUBACCOUNT, new Registration(WH_KEPT, "whsec_made-up-for-the-test"));
            EnsureWebhookResult updated = Recipe02RegisterWebhookPerSubaccount.ensureWebhook(drifted.client, registrations, SUBACCOUNT, RECEIVER, TYPES);
            assertEquals(List.of("login", "GET /webhooks", "PATCH /webhooks/" + WH_KEPT), drifted.calls());
            JsonObject sent = MockApi.json(drifted.apiRequests().get(1).getBodyAsString());
            assertEquals(MockApi.GSON.toJsonTree(TYPES), sent.get("eventTypes"));
            assertEquals(1, sent.size());
            assertTrue(updated.updated);
        }
    }

    @Test
    void aSavedSecretWhoseWebhookIsGone() {
        try (MockApi mock = new MockApi()) {
            String url = Recipe02RegisterWebhookPerSubaccount.webhookUrlFor(RECEIVER, SUBACCOUNT);
            mock.answer("GET", "/webhooks", 200, MockApi.page("items", new ArrayList<>(), null));
            mock.answer("POST", "/webhooks", 201, created(WH_NEW, url, "whsec_second-made-up"));
            Registrations registrations = new Registrations();
            registrations.saved.put(SUBACCOUNT, new Registration(UUID.fromString("00000000-0000-4000-8000-0000000000b9"), "whsec_old"));
            EnsureWebhookResult result = Recipe02RegisterWebhookPerSubaccount.ensureWebhook(mock.client, registrations, SUBACCOUNT, RECEIVER, TYPES);
            assertEquals(List.of("login", "GET /webhooks", "POST /webhooks"), mock.calls());
            assertTrue(result.created);
            assertEquals(WH_NEW, registrations.saved.get(SUBACCOUNT).webhookId);
            assertEquals("whsec_second-made-up", registrations.saved.get(SUBACCOUNT).secret);
        }
    }

}
