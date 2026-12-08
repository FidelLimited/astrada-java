package co.astrada.client.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.JSON;
import co.astrada.client.NotFoundException;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Transactions.messageIds and client.transactions().messages(transaction) against a local server. Hand-written. */
class TransactionsHelpersTest {
    private static final String TOKEN = "{\"access_token\":\"token-1\",\"token_type\":\"Bearer\",\"expires_in\":300}";
    private static final String A = "00000000-0000-4000-8000-0000000000a1";
    private static final String B = "00000000-0000-4000-8000-0000000000b2";
    private static final String C = "00000000-0000-4000-8000-0000000000c3";
    private static final String D = "00000000-0000-4000-8000-0000000000d4";

    private MockWebServer server;

    @BeforeEach
    void start() throws Exception {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void stop() throws Exception {
        server.shutdown();
    }

    private ApiClient client() {
        return Astrada.builder().baseUrl(server.url("/").toString())
                .credentials("acct-1", "client-1", "secret-1").maxRetries(0).build();
    }

    /** A transaction read from JSON whose _links.messages are {@code links} (each a JSON value). */
    private static Transaction transaction(String... links) {
        String body = "{\"id\":\"00000000-0000-4000-8000-000000000001\",\"_links\":{\"self\":{\"href\":\"/transactions/1\"},"
                + "\"messages\":[" + String.join(",", links) + "]}}";
        return JSON.getGson().fromJson(body, Transaction.class);
    }

    private static String href(String href) {
        return "{\"href\":\"" + href + "\"}";
    }

    private static MockResponse message(String id, String createdDateTime) {
        String created = createdDateTime == null ? "" : ",\"createdDateTime\":\"" + createdDateTime + "\"";
        return new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
                .setBody("{\"_links\":{\"self\":{\"href\":\"/transaction-messages/" + id + "\"}},\"id\":\"" + id
                        + "\",\"messageType\":\"AUTH_REQU\",\"dateTime\":\"2026-11-28T03:26:08\"" + created + "}");
    }

    private List<String> apiPaths() throws InterruptedException {
        List<String> paths = new ArrayList<>();
        RecordedRequest r;
        while ((r = server.takeRequest(100, TimeUnit.MILLISECONDS)) != null) {
            if (!r.getPath().contains("openid-connect")) {
                paths.add(r.getMethod() + " " + r.getPath());
            }
        }
        return paths;
    }

    @Test
    void messageIdsReadsFullUrlsBarePathsAndBareStringLinksInLinkOrder() {
        Transaction t = transaction(
                href("https://api.astrada.co/transaction-messages/" + B),
                href("/transaction-messages/" + A),
                "\"/transaction-messages/" + C + "\"", // a link sent as a bare string
                href("/transaction-messages/" + D + "/?expand=x#top"));
        assertEquals(List.of(UUID.fromString(B), UUID.fromString(A), UUID.fromString(C), UUID.fromString(D)),
                Transactions.messageIds(t));
    }

    @Test
    void aLinkWithNoIdIsSkipped() {
        Transaction t = transaction(
                "{}",                                  // no href
                href(""),
                href("/"),
                href("/transaction-messages/"),        // last segment is not an id
                href("https://api.astrada.co"),
                href("?id=" + A),                      // only a query
                href("/transaction-messages/1-2-3-4-5"), // a short form UUID.fromString would accept
                href("/transaction-messages/" + A));
        assertEquals(List.of(UUID.fromString(A)), Transactions.messageIds(t));
        assertNull(Transactions.idOf(null));
    }

    @Test
    void aTransactionWithoutMessageLinksHasNoIds() {
        assertEquals(List.of(), Transactions.messageIds(new Transaction()));
        assertEquals(List.of(), Transactions.messageIds(JSON.getGson().fromJson("{\"_links\":{}}", Transaction.class)));
        assertThrows(NullPointerException.class, () -> Transactions.messageIds(null));
    }

    @Test
    void messagesReadsEachOneInLinkOrderAndSortsByRecordedTime() throws Exception {
        // Link order A, B, C, D. Recorded: B first, then A and D at the same time, C unreadable.
        server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(TOKEN));
        server.enqueue(message(A, "2026-11-28T03:26:10.145Z"));
        server.enqueue(message(B, "2026-11-28T04:26:10.145+02:00")); // 02:26:10Z, the earliest
        server.enqueue(message(C, ""));                               // an empty date-time reads as null
        server.enqueue(message(D, "2026-11-28T03:26:10.145Z"));
        Transaction t = transaction(href("/transaction-messages/" + A), href("/transaction-messages/" + B),
                href("/transaction-messages/" + C), href("/transaction-messages/" + D));

        List<TransactionMessage> messages = client().transactions().messages(t);

        assertEquals(List.of(B, A, D, C), messages.stream().map(m -> m.getId().toString()).collect(Collectors.toList()));
        assertNull(messages.get(3).getCreatedDateTime());
        assertEquals(List.of("GET /transaction-messages/" + A, "GET /transaction-messages/" + B,
                "GET /transaction-messages/" + C, "GET /transaction-messages/" + D), apiPaths());
        assertThrows(UnsupportedOperationException.class, () -> messages.add(null));
    }

    @Test
    void aMessageWithoutCreatedDateTimeGoesLast() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(TOKEN));
        server.enqueue(message(A, null));
        server.enqueue(message(B, "2026-11-28T03:26:10Z"));
        Transaction t = transaction(href("/transaction-messages/" + A), href("/transaction-messages/" + B));
        assertEquals(List.of(B, A), client().transactions().messages(t).stream()
                .map(m -> m.getId().toString()).collect(Collectors.toList()));
    }

    @Test
    void aFailedReadIsThrownAsItIsAndStopsTheReads() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(TOKEN));
        server.enqueue(message(A, "2026-11-28T03:26:10Z"));
        server.enqueue(new MockResponse().setResponseCode(404).setHeader("Content-Type", "application/problem+json")
                .setBody("{\"title\":\"Not Found\",\"status\":404,\"detail\":\"Transaction message not found\"}"));
        Transaction t = transaction(href("/transaction-messages/" + A), href("/transaction-messages/" + B),
                href("/transaction-messages/" + C));
        ApiClient client = client();

        NotFoundException e = assertThrows(NotFoundException.class, () -> client.transactions().messages(t));

        assertEquals(404, e.getStatus());
        assertEquals(List.of("GET /transaction-messages/" + A, "GET /transaction-messages/" + B), apiPaths());
    }

    @Test
    void aTransactionWithoutMessagesMakesNoCall() throws Exception {
        assertEquals(List.of(), client().transactions().messages(transaction()));
        assertEquals(List.of(), apiPaths());
        assertThrows(NullPointerException.class, () -> client().transactions().messages(null));
    }
}
