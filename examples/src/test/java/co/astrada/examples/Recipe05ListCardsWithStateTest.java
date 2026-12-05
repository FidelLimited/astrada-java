package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.astrada.examples.Recipe05ListCardsWithState.CardRow;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Recipe05ListCardsWithStateTest {
    static final UUID SUBACCOUNT = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final UUID CARD_A = UUID.fromString("00000000-0000-4000-8000-00000000aaaa");
    static final UUID CARD_B = UUID.fromString("00000000-0000-4000-8000-00000000bbbb");
    static final UUID CARD_C = UUID.fromString("00000000-0000-4000-8000-00000000cccc");

    static UUID s(int n) {
        return UUID.fromString("00000000-0000-4000-8000-0000000000c" + n);
    }

    static JsonObject sub(UUID id, UUID cardId, String state, String createdAt, boolean withCard) {
        JsonObject body = MockApi.recorded("GET_card-subscriptions.200.json").getAsJsonObject("_embedded")
                .getAsJsonArray("cardSubscriptions").get(0).getAsJsonObject();
        body.addProperty("id", id.toString());
        body.addProperty("cardId", cardId.toString());
        body.addProperty("state", state);
        body.addProperty("createdAt", createdAt);
        body.addProperty("subaccountId", SUBACCOUNT.toString());
        if (withCard) {
            JsonObject card = MockApi.recorded("GET_cards_id.200.json");
            card.addProperty("id", cardId.toString());
            card.addProperty("last4digits", cardId.toString().substring(32));
            card.addProperty("expiryMonth", 3);
            card.addProperty("expiryYear", 2029);
            JsonObject embedded = new JsonObject();
            embedded.add("card", card);
            body.add("_embedded", embedded);
        }
        return body;
    }

    @Test
    void oneRowPerCard() {
        try (MockApi mock = new MockApi()) {
            // Card A: re-enrolled; the active subscription is older than the deactivated one.
            // Card B: no active one; the newest wins. Card C: pending, and its card was not embedded.
            mock.answer("GET", "/card-subscriptions", 200, MockApi.page("cardSubscriptions", List.of(
                    sub(s(1), CARD_A, "deactivated", "2026-11-20T00:00:00.000Z", true),
                    sub(s(2), CARD_B, "expired", "2026-01-01T00:00:00.000Z", true)),
                    "/card-subscriptions?subaccountId=" + SUBACCOUNT + "&expand=card&limit=100&offset=2"));
            mock.answer("GET", "/card-subscriptions", "offset", "2", 200, MockApi.page("cardSubscriptions", List.of(
                    sub(s(3), CARD_A, "active", "2026-10-01T00:00:00.000Z", true),
                    sub(s(4), CARD_B, "deactivated", "2026-06-01T00:00:00.000Z", true),
                    sub(s(5), CARD_C, "pending", "2026-11-01T00:00:00.000Z", false)), null));

            List<CardRow> rows = Recipe05ListCardsWithState.cardsWithState(mock.client, SUBACCOUNT);

            assertEquals(List.of("login", "GET /card-subscriptions", "GET /card-subscriptions"), mock.calls());
            LoggedRequest first = mock.apiRequests().get(0);
            assertEquals(SUBACCOUNT.toString(), MockApi.query(first, "subaccountId"));
            assertEquals("card", MockApi.query(first, "expand"));
            assertEquals("100", MockApi.query(first, "limit"));
            assertEquals("2", MockApi.query(mock.apiRequests().get(1), "offset"));
            Map<UUID, CardRow> byCard = new HashMap<>();
            rows.forEach(r -> byCard.put(r.cardId, r));
            assertEquals(3, rows.size());
            CardRow a = byCard.get(CARD_A);
            assertEquals("aaaa", a.last4);
            assertEquals("mastercard", a.network);
            assertEquals("03/2029", a.expiry);
            assertEquals("active", a.state);
            assertEquals(s(3), a.subscriptionId);
            assertEquals(s(4), byCard.get(CARD_B).subscriptionId);
            assertEquals("deactivated", byCard.get(CARD_B).state);
            assertEquals("pending", byCard.get(CARD_C).state);
            assertNull(byCard.get(CARD_C).last4);
        }
    }
}
