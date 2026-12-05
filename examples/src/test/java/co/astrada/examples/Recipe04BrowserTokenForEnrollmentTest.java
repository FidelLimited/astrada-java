package co.astrada.examples;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.examples.Recipe04BrowserTokenForEnrollment.SdkClient;
import co.astrada.examples.Recipe04BrowserTokenForEnrollment.Sessions;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class Recipe04BrowserTokenForEnrollmentTest {
    static final String SUBACCOUNT = "00000000-0000-4000-8000-0000000000a1";
    static final String OTHER = "00000000-0000-4000-8000-0000000000a2";
    static final List<String> SCOPES = Recipe04BrowserTokenForEnrollment.ALLOWED_SCOPES;

    static final Sessions SESSIONS = new Sessions() {
        @Override public String userOf(HttpExchange exchange) {
            return "session=ada".equals(exchange.getRequestHeaders().getFirst("Cookie")) ? "ada" : null;
        }
        @Override public boolean owns(String userId, String subaccountId) {
            return "ada".equals(userId) && SUBACCOUNT.equals(subaccountId);
        }
    };

    /** A login that states these scopes; the backend client's own id and secret. */
    static ApiClient client(MockApi mock, String scopes, boolean production) {
        mock.server.stubFor(post(urlPathMatching("/auth/realms/[^/]+/protocol/openid-connect/token")).atPriority(1)
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"access_token\":\"token-for-sdk-client\",\"token_type\":\"Bearer\",\"expires_in\":300,"
                                + "\"scope\":\"" + scopes + "\"}")));
        Astrada.Builder builder = Astrada.builder().credentials("test-account", "backend-client", "backend-secret").maxRetries(0);
        return (production ? builder.baseUrl(mock.server.baseUrl()) : builder.sandboxBaseUrl(mock.server.baseUrl())).build();
    }

    /** The client ids the logins were made with. */
    static List<String> logins(MockApi mock) {
        List<String> ids = new ArrayList<>();
        for (LoggedRequest r : mock.requests()) {
            if (r.getUrl().contains("/protocol/openid-connect/token")) {
                ids.add(r.formParameters().get("client_id").getValues().get(0));
            }
        }
        return ids;
    }

    static HttpResponse<String> ask(String base, String subaccountId, String cookie) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + "/your-backend/astrada-sdk-token?subaccountId=" + subaccountId));
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    static String serve(HttpServer server) {
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void onlyASignedInOwnerGetsATokenMintedWithTheSdkClient() throws Exception {
        try (MockApi mock = new MockApi()) {
            ApiClient client = client(mock, String.join(" ", SCOPES), false);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", Recipe04BrowserTokenForEnrollment.sdkTokenRoute(client,
                    new SdkClient("sdk-client", "sdk-secret", SCOPES), SESSIONS));
            String base = serve(server);
            try {
                assertEquals(401, ask(base, SUBACCOUNT, null).statusCode()); // not signed in
                assertEquals(403, ask(base, OTHER, "session=ada").statusCode()); // not hers
                assertEquals(List.of(), logins(mock), "no token is minted for a refused caller");
                HttpResponse<String> first = ask(base, SUBACCOUNT, "session=ada");
                assertEquals(200, first.statusCode());
                assertEquals("no-store", first.headers().firstValue("Cache-Control").orElse(null));
                assertTrue(first.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
                assertEquals("token-for-sdk-client", first.body());
                assertEquals(200, ask(base, SUBACCOUNT, "session=ada").statusCode());
            } finally {
                server.stop(0);
            }
            // Two logins, both as the SDK client; the backend client never logged in, so its token never left.
            assertEquals(List.of("sdk-client", "sdk-client"), logins(mock));
            assertEquals(List.of("login", "login"), mock.calls());
        }
    }

    @Test
    void anSdkClientWithAnExtraScopeGets502AndNoToken() throws Exception {
        try (MockApi mock = new MockApi()) {
            ApiClient client = client(mock, String.join(" ", SCOPES) + " banking:admin", false);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", Recipe04BrowserTokenForEnrollment.sdkTokenRoute(client,
                    new SdkClient("sdk-client", "sdk-secret", SCOPES), SESSIONS));
            String base = serve(server);
            try {
                HttpResponse<String> answer = ask(base, SUBACCOUNT, "session=ada");
                assertEquals(502, answer.statusCode());
                assertEquals("", answer.body());
            } finally {
                server.stop(0);
            }
            assertEquals(List.of("sdk-client"), logins(mock));
        }
    }

    @Test
    void theBackendClientInProductionIs502BeforeAnyLogin() throws Exception {
        try (MockApi mock = new MockApi()) {
            ApiClient client = client(mock, String.join(" ", SCOPES), true);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", Recipe04BrowserTokenForEnrollment.sdkTokenRoute(client,
                    new SdkClient("backend-client", "backend-secret", SCOPES), SESSIONS));
            String base = serve(server);
            try {
                assertEquals(502, ask(base, SUBACCOUNT, "session=ada").statusCode());
            } finally {
                server.stop(0);
            }
            assertEquals(List.of(), logins(mock));
        }
    }

    @Test
    void allowedScopesFor() {
        assertNull(Recipe04BrowserTokenForEnrollment.allowedScopesFor("sandbox", true));
        assertEquals(SCOPES, Recipe04BrowserTokenForEnrollment.allowedScopesFor("sandbox", false));
        assertEquals(SCOPES, Recipe04BrowserTokenForEnrollment.allowedScopesFor("production", true));
        assertFalse(SCOPES.contains("banking:admin") || SCOPES.contains("webhooks:write"));
    }
}
