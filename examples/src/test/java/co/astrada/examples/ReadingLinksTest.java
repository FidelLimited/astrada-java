package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.astrada.client.ApiClient;
import co.astrada.client.model.Link;
import co.astrada.examples.Recipe04BrowserTokenForEnrollment.SdkClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The recipes read URLs and links with string methods, not regular expressions: the edge cases. */
class ReadingLinksTest {
    private static final String ID = "00000000-0000-4000-8000-000000000001";

    @Test
    void theWebhookUrlDropsEveryTrailingSlash() {
        UUID subaccount = UUID.fromString(ID);
        String want = "https://hooks.example/astrada/webhooks/" + ID;
        assertEquals(want, Recipe02RegisterWebhookPerSubaccount.webhookUrlFor("https://hooks.example", subaccount));
        assertEquals(want, Recipe02RegisterWebhookPerSubaccount.webhookUrlFor("https://hooks.example///", subaccount));
        assertEquals("/astrada/webhooks/" + ID, Recipe02RegisterWebhookPerSubaccount.webhookUrlFor("//", subaccount));
    }

    @Test
    void theMessageIdIsTheLastNonEmptySegmentBeforeTheQuery() {
        UUID want = UUID.fromString(ID);
        assertEquals(want, Recipe06TransactionsAndMessages.messageIdOf(new Link().href("/transaction-messages/" + ID + "/")));
        assertEquals(want, Recipe06TransactionsAndMessages.messageIdOf(new Link().href("/transaction-messages/" + ID + "//?a=/b")));
        assertEquals(want, Recipe06TransactionsAndMessages.messageIdOf(new Link().href(ID)));
        assertThrows(IllegalArgumentException.class, () -> Recipe06TransactionsAndMessages.messageIdOf(new Link().href("///")));
        assertThrows(IllegalArgumentException.class, () -> Recipe06TransactionsAndMessages.messageIdOf(new Link().href("?x=" + ID)));
        assertThrows(IllegalArgumentException.class, () -> Recipe06TransactionsAndMessages.messageIdOf(new Link()));
    }

    @Test
    void theTokenRouteReadsItsQueryPastEmptyAndEncodedEntries() throws Exception {
        try (MockApi mock = new MockApi()) {
            ApiClient client = Recipe04BrowserTokenForEnrollmentTest.client(mock,
                    String.join(" ", Recipe04BrowserTokenForEnrollmentTest.SCOPES), false);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", Recipe04BrowserTokenForEnrollment.sdkTokenRoute(client,
                    new SdkClient("sdk-client", "sdk-secret", Recipe04BrowserTokenForEnrollmentTest.SCOPES),
                    Recipe04BrowserTokenForEnrollmentTest.SESSIONS));
            String base = Recipe04BrowserTokenForEnrollmentTest.serve(server);
            try {
                String sub = Recipe04BrowserTokenForEnrollmentTest.SUBACCOUNT;
                assertEquals(200, ask(base, "?&&x=1&subaccount%49d=" + sub + "&"), "%49 is I");
                assertEquals(200, ask(base, "?=y&subaccountId=" + sub));
                assertEquals(403, ask(base, "?subaccountIdx=" + sub + "&subaccountId=" + Recipe04BrowserTokenForEnrollmentTest.OTHER));
            } finally {
                server.stop(0);
            }
        }
    }

    private static int ask(String base, String query) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/your-backend/astrada-sdk-token" + query))
                .header("Cookie", "session=ada").build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
