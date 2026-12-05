package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.astrada.client.model.Link;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class Recipe06TransactionsAndMessagesTest {
    static final UUID SUBACCOUNT = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final String M_AUTH = "00000000-0000-4000-8000-0000000000d1";
    static final String M_CLEAR = "00000000-0000-4000-8000-0000000000d2";
    static final String M_OTHER = "00000000-0000-4000-8000-0000000000d3";
    static final String T1 = "00000000-0000-4000-8000-0000000000e1";
    static final String T2 = "00000000-0000-4000-8000-0000000000e2";
    static final String T3 = "00000000-0000-4000-8000-0000000000e3";
    static final Map<String, String> RECORDED_AT = Map.of(M_AUTH, "2026-11-28T03:26:10.145Z",
            M_CLEAR, "2026-11-29T05:00:00.000Z", M_OTHER, "2026-11-27T01:00:00.000Z");

    static JsonObject transaction(String id, List<String> messageIds) {
        JsonObject body = MockApi.recorded("GET_transactions_id.200.json");
        body.remove("_embedded");
        JsonArray links = new JsonArray();
        for (int i = 0; i < messageIds.size(); i++) {
            // The first link as a bare path: the API has sent links that way (recorded message self).
            if (i == 0) {
                links.add(new JsonPrimitive("/transaction-messages/" + messageIds.get(i)));
            } else {
                links.add(MockApi.json("{\"href\":\"/transaction-messages/" + messageIds.get(i) + "\"}"));
            }
        }
        body.getAsJsonObject("_links").add("messages", links);
        body.addProperty("id", id);
        body.addProperty("subaccountId", SUBACCOUNT.toString());
        return body;
    }

    static MockApi transactionsMock() {
        MockApi mock = new MockApi();
        mock.answer("GET", "/transactions", 200, MockApi.page("transactions",
                List.of(transaction(T1, List.of(M_CLEAR, M_AUTH)), transaction(T2, List.of())),
                "/transactions?subaccountId=" + SUBACCOUNT + "&limit=50&cursor=c2"));
        mock.answer("GET", "/transactions", "cursor", "c2", 200, MockApi.page("transactions", List.of(transaction(T3, List.of(M_OTHER))), null));
        for (String id : RECORDED_AT.keySet()) {
            JsonObject message = MockApi.recorded("GET_transaction-messages_id.200.json");
            message.addProperty("id", id);
            message.addProperty("createdDateTime", RECORDED_AT.get(id));
            message.addProperty("messageType", id.equals(M_CLEAR) ? "FINL_ADVC" : "AUTH_REQU");
            mock.answer("GET", "/transaction-messages/" + id, 200, message);
        }
        return mock;
    }

    @Test
    void everyPageAndEachTransactionsMessagesInRecordedOrder() {
        try (MockApi mock = transactionsMock()) {
            List<String> seen = new ArrayList<>();
            Recipe06TransactionsAndMessages.forEachTransaction(mock.client, SUBACCOUNT, null, item -> seen.add(
                    item.transaction.getId() + " " + item.messages.stream().map(m -> m.getId() + ":" + m.getMessageType())
                            .collect(Collectors.toList())));
            assertEquals(List.of(T1 + " [" + M_AUTH + ":AUTH_REQU, " + M_CLEAR + ":FINL_ADVC]", T2 + " []",
                    T3 + " [" + M_OTHER + ":AUTH_REQU]"), seen);
            // Pages are read as the loop reaches them.
            assertEquals(List.of("login", "GET /transactions", "GET /transaction-messages/" + M_CLEAR,
                    "GET /transaction-messages/" + M_AUTH, "GET /transactions", "GET /transaction-messages/" + M_OTHER), mock.calls());
            assertEquals(SUBACCOUNT.toString(), MockApi.query(mock.apiRequests().get(0), "subaccountId"));
            assertEquals("50", MockApi.query(mock.apiRequests().get(0), "limit"));
            assertEquals("desc", MockApi.query(mock.apiRequests().get(0), "order"), "newest first, as the header says");
            assertEquals("c2", MockApi.query(mock.apiRequests().get(3), "cursor"));
        }
    }

    @Test
    void aCapStopsReadingPages() {
        try (MockApi mock = transactionsMock()) {
            List<String> ids = new ArrayList<>();
            Recipe06TransactionsAndMessages.forEachTransaction(mock.client, SUBACCOUNT, 1, item -> ids.add(item.transaction.getId().toString()));
            assertEquals(List.of(T1), ids);
            assertEquals(List.of("login", "GET /transactions", "GET /transaction-messages/" + M_CLEAR,
                    "GET /transaction-messages/" + M_AUTH), mock.calls());
        }
        String id = "00000000-0000-4000-8000-0000000000f1";
        assertEquals(UUID.fromString(id), Recipe06TransactionsAndMessages.messageIdOf(new Link().href("/transaction-messages/" + id)));
        assertEquals(UUID.fromString(id), Recipe06TransactionsAndMessages.messageIdOf(new Link().href("https://api.example/transaction-messages/" + id + "?x=1")));
        assertThrows(IllegalArgumentException.class, () -> Recipe06TransactionsAndMessages.messageIdOf(new Link().href("")));
    }
}
