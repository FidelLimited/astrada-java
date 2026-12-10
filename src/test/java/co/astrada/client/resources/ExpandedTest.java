package co.astrada.client.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.JSON;
import co.astrada.client.model.Card;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.Transaction;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;

/** Expanded.of: the resources expand added, without _embedded. Hand-written. */
class ExpandedTest {
    private static final String CARD_ID = "00000000-0000-4000-8000-000000000004";
    private static final String CARD = "{\"id\":\"" + CARD_ID + "\",\"last4digits\":\"1234\",\"network\":\"mastercard\","
            + "\"_links\":{\"self\":{\"href\":\"/cards/" + CARD_ID + "\"}}}";
    private static final String CARDHOLDER = "{\"firstName\":\"Alex\",\"lastName\":\"Example\"}";
    private static final String SUBSCRIPTION = "{\"id\":\"00000000-0000-4000-8000-000000000005\",\"cardId\":\"" + CARD_ID
            + "\",\"state\":\"active\",\"_links\":{\"self\":{\"href\":\"/card-subscriptions/00000000-0000-4000-8000-000000000005\"}}}";

    private static <T> T read(String json, Class<T> type) {
        return JSON.getGson().fromJson(json, type);
    }

    @Test
    void aTransactionGivesEachExpandedResource() {
        Transaction t = read("{\"id\":\"00000000-0000-4000-8000-000000000001\",\"_embedded\":{\"card\":" + CARD
                + ",\"cardSubscription\":" + SUBSCRIPTION + ",\"cardholder\":" + CARDHOLDER + "}}", Transaction.class);
        Expanded.ForTransaction e = Expanded.of(t);
        assertEquals("1234", e.getCard().get().getLast4digits());
        assertEquals("active", e.getCardSubscription().get().getStateRawValue());
        assertEquals("Alex", e.getCardholder().get().getFirstName());
    }

    @Test
    void aKeyNotAskedForOrGoneIsEmpty() {
        // Only card was asked for, or the cardholder no longer exists: the other keys are absent.
        Expanded.ForTransaction some = Expanded.of(read("{\"_embedded\":{\"card\":" + CARD + "}}", Transaction.class));
        assertEquals("1234", some.getCard().get().getLast4digits());
        assertFalse(some.getCardSubscription().isPresent());
        assertFalse(some.getCardholder().isPresent());
        // No expand at all: no _embedded.
        Expanded.ForTransaction none = Expanded.of(read("{\"id\":\"00000000-0000-4000-8000-000000000001\"}", Transaction.class));
        assertFalse(none.getCard().isPresent());
        assertFalse(none.getCardSubscription().isPresent());
        assertFalse(none.getCardholder().isPresent());
        assertFalse(Expanded.of(new Transaction()).getCard().isPresent());
    }

    @Test
    void aCardSubscriptionGivesItsCardAndCardholder() {
        CardSubscription s = read(SUBSCRIPTION.substring(0, SUBSCRIPTION.length() - 1) + ",\"_embedded\":{\"card\":" + CARD + "}}",
                CardSubscription.class);
        assertEquals(UUID.fromString(CARD_ID), Expanded.of(s).getCard().get().getId());
        assertFalse(Expanded.of(s).getCardholder().isPresent());
        assertFalse(Expanded.of(read(SUBSCRIPTION, CardSubscription.class)).getCard().isPresent());
    }

    @Test
    void aCardGivesItsCardholder() {
        Card card = read(CARD.substring(0, CARD.length() - 1) + ",\"_embedded\":{\"cardholder\":" + CARDHOLDER + "}}", Card.class);
        assertEquals("Example", Expanded.of(card).getCardholder().get().getLastName());
        assertFalse(Expanded.of(read(CARD, Card.class)).getCardholder().isPresent());
    }

    @Test
    void aNullResourceIsRefused() {
        assertThrows(NullPointerException.class, () -> Expanded.of((Transaction) null));
        assertThrows(NullPointerException.class, () -> Expanded.of((CardSubscription) null));
        assertThrows(NullPointerException.class, () -> Expanded.of((Card) null));
    }

    @Test
    void aListCallWithExpandGivesEachItemsCard() throws Exception {
        MockWebServer server = new MockWebServer();
        server.start();
        try {
            server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
                    .setBody("{\"access_token\":\"token-1\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
            String withCard = SUBSCRIPTION.substring(0, SUBSCRIPTION.length() - 1) + ",\"_embedded\":{\"card\":" + CARD + "}}";
            server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
                    .setBody("{\"_embedded\":{\"cardSubscriptions\":[" + withCard + "," + SUBSCRIPTION + "]},"
                            + "\"_links\":{\"self\":{\"href\":\"/card-subscriptions\"}},\"totalItems\":2}"));
            ApiClient client = Astrada.builder().baseUrl(server.url("/").toString())
                    .credentials("acct-1", "client-1", "secret-1").maxRetries(0).build();

            List<CardSubscription> items = client.cardSubscriptions().list(ListCardSubscriptionsRequest.builder()
                    .subaccountId(UUID.randomUUID()).expand("card").build()).getItems();

            assertEquals("1234", Expanded.of(items.get(0)).getCard().map(Card::getLast4digits).orElse(null));
            assertEquals("(no card)", Expanded.of(items.get(1)).getCard().map(Card::getLast4digits).orElse("(no card)"));
            RecordedRequest sent;
            do {
                sent = server.takeRequest(5, TimeUnit.SECONDS);
            } while (sent.getPath().contains("openid-connect"));
            assertEquals("card", sent.getRequestUrl().queryParameter("expand"));
        } finally {
            server.shutdown();
        }
    }
}
