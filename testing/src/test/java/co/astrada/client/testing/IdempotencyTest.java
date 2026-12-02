package co.astrada.client.testing;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ApiClient;
import co.astrada.client.ApiResponse;
import co.astrada.client.ConflictException;
import co.astrada.client.IdempotencyKeyReusedException;
import co.astrada.client.Pair;
import co.astrada.client.ServerException;
import co.astrada.client.http.Idempotency;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.Call;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * C15 with WireMock: a create whose operation declares the {@code Idempotency-Key} header is sent
 * with a generated key and retried under that same key (503, then 409 IDEMPOTENCY_KEY_IN_FLIGHT,
 * then the result); a create without the header is sent once. The declared operation here is built
 * the way the generated API classes build a call with a header parameter, and
 * theRealWebhookCreateFollowsTheDefinition checks client.webhooks().create before and after the
 * definition declares the header (api-spec #714).
 */
class IdempotencyTest {
    private WireMockServer server;
    private ApiClient client;

    @BeforeEach
    void start() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        AstradaMock.register(server);
        // The SDK's default retries (AstradaMock.client turns them off).
        client = co.astrada.client.Astrada.builder().sandboxBaseUrl(server.baseUrl())
                .credentials("mock-account", "mock-client", "mock-secret").build();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    /**
     * POST /things as the client layer sends a create whose operation declares Idempotency-Key: the
     * generated call, with the key, run inside Idempotency.declared.
     */
    private ApiResponse<JsonObject> createThing(String idempotencyKey) {
        return Idempotency.declared(() -> sendThing(idempotencyKey));
    }

    /** The same POST with the header but outside a declared operation (a key added by hand). */
    private ApiResponse<JsonObject> sendThing(String idempotencyKey) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
        headers.put("Idempotency-Key", Idempotency.keyOr(idempotencyKey));
        Call call = client.buildCall(null, "/things", "POST", new ArrayList<Pair>(), new ArrayList<Pair>(),
                java.util.Collections.singletonMap("name", "Shop"), headers, new HashMap<>(), new HashMap<>(),
                new String[0], null);
        return client.execute(call, new TypeToken<JsonObject>() {}.getType());
    }

    private void stubSequence(String path, String... statesAndBodies) {
        String state = Scenario.STARTED;
        for (int i = 0; i < statesAndBodies.length; i += 2) {
            String next = "step" + i;
            int status = Integer.parseInt(statesAndBodies[i]);
            server.stubFor(post(urlEqualTo(path)).inScenario(path).whenScenarioStateIs(state)
                    .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json")
                            .withHeader("Retry-After", "0")
                            .withHeader("Idempotent-Replayed", status < 300 && i > 0 ? "true" : "false")
                            .withBody(statesAndBodies[i + 1]))
                    .willSetStateTo(next));
            state = next;
        }
    }

    @Test
    void aDeclaredCreateIsRetriedUnderOneKey() {
        stubSequence("/things",
                "503", "{}",
                "409", "{\"code\":\"IDEMPOTENCY_KEY_IN_FLIGHT\"}",
                "201", "{\"id\":\"t-1\"}");

        ApiResponse<JsonObject> response = createThing(null);

        assertEquals(201, response.getStatusCode());
        assertEquals("true", response.getHeaders().get("Idempotent-Replayed").get(0));
        List<LoggedRequest> sent = server.findAll(postRequestedFor(urlEqualTo("/things")));
        assertEquals(3, sent.size());
        String key = sent.get(0).getHeader("Idempotency-Key");
        assertTrue(key.matches("[0-9a-f-]{36}"), key);
        String correlationId = sent.get(0).getHeader("x-correlation-id");
        for (LoggedRequest r : sent) {
            assertEquals(key, r.getHeader("Idempotency-Key"), "the same key on every attempt");
            assertEquals(correlationId, r.getHeader("x-correlation-id"), "the same correlation id on every attempt");
        }
    }

    @Test
    void aDeclaredCreateIsRetriedAfterA408() {
        stubSequence("/things", "408", "{}", "201", "{\"id\":\"t-1\"}");
        assertEquals(201, createThing(null).getStatusCode());
        assertEquals(2, server.findAll(postRequestedFor(urlEqualTo("/things"))).size());
    }

    @Test
    void aKeyStillInFlightAfterTheRetriesIsAConflictWithItsCode() {
        // The retry check reads the 409 body with peekBody, so the body is still there for the error
        // the caller gets once the retries (two by default) are used up.
        String inFlight = "{\"code\":\"IDEMPOTENCY_KEY_IN_FLIGHT\"}";
        stubSequence("/things", "409", inFlight, "409", inFlight, "409", inFlight, "201", "{}");
        ConflictException e = assertThrows(ConflictException.class, () -> createThing(null));
        assertEquals("IDEMPOTENCY_KEY_IN_FLIGHT", e.getCode());
        assertEquals(3, server.findAll(postRequestedFor(urlEqualTo("/things"))).size());
    }

    @Test
    void aKeyAddedByHandToAnUndeclaredCallIsNotRetried() {
        stubSequence("/things", "503", "{}", "201", "{\"id\":\"t-1\"}");
        assertThrows(ServerException.class, () -> sendThing("order-42"));
        assertEquals(1, server.findAll(postRequestedFor(urlEqualTo("/things"))).size());
    }

    @Test
    void theCallersKeyIsUsed() {
        stubSequence("/things", "201", "{\"id\":\"t-1\"}");
        createThing("order-42");
        server.verify(postRequestedFor(urlEqualTo("/things")).withHeader("Idempotency-Key", equalTo("order-42")));
    }

    @Test
    void anotherConflictIsNotRetried() {
        stubSequence("/things", "409", "{\"code\":\"ALREADY_EXISTS\"}", "201", "{}");
        assertThrows(ConflictException.class, () -> createThing(null));
        assertEquals(1, server.findAll(postRequestedFor(urlEqualTo("/things"))).size());
    }

    @Test
    void aReusedKeyIsANamedErrorAndNotRetried() {
        stubSequence("/things", "422", "{\"code\":\"IDEMPOTENCY_KEY_REUSED\"}", "201", "{}");
        assertThrows(IdempotencyKeyReusedException.class, () -> createThing("order-42"));
        assertEquals(1, server.findAll(postRequestedFor(urlEqualTo("/things"))).size());
    }

    @Test
    void aCreateWhoseOperationDeclaresNoKeyIsSentOnce() throws Exception {
        // POST /bank-links declares no Idempotency-Key (neither now nor in api-spec #714).
        stubSequence("/bank-links", "503", "{}", "201", "{}");
        assertThrows(ServerException.class,
                () -> client.bankLinks().create(filled(co.astrada.client.model.BankLinkCreateParams.class)));
        List<LoggedRequest> sent = server.findAll(postRequestedFor(urlEqualTo("/bank-links")));
        assertEquals(1, sent.size());
        assertEquals(null, sent.get(0).getHeader("Idempotency-Key"));
    }

    /**
     * client.webhooks().create follows the definition: once POST /webhooks declares Idempotency-Key
     * (api-spec #714) the generated createWebhook takes it, and the create is sent with a key and
     * retried under it; before that, it is sent once without one.
     */
    @Test
    void theRealWebhookCreateFollowsTheDefinition() throws Exception {
        boolean declared = false;
        for (java.lang.reflect.Method m : co.astrada.client.api.WebhooksApi.class.getMethods()) {
            declared |= m.getName().equals("createWebhook") && m.getParameterCount() == 2;
        }
        stubSequence("/webhooks", "503", "{}", "409", "{\"code\":\"IDEMPOTENCY_KEY_IN_FLIGHT\"}", "201", "{}");
        try {
            client.webhooks().create(filled(co.astrada.client.model.WebhookCreateParams.class));
        } catch (RuntimeException expected) {
            // The 503 (no key), or the 201's empty body (keyed): the requests are what is checked.
        }
        List<LoggedRequest> sent = server.findAll(postRequestedFor(urlEqualTo("/webhooks")));
        if (declared) {
            assertEquals(3, sent.size());
            String key = sent.get(0).getHeader("Idempotency-Key");
            assertTrue(key != null && key.matches("[0-9a-f-]{36}"), String.valueOf(key));
            for (LoggedRequest r : sent) {
                assertEquals(key, r.getHeader("Idempotency-Key"));
            }
        } else {
            assertEquals(1, sent.size());
            assertEquals(null, sent.get(0).getHeader("Idempotency-Key"));
        }
    }

    /** {@code model} with every required top-level field set (types only; the values do not matter here). */
    static <T> T filled(Class<T> model) throws Exception {
        T body = model.getConstructor().newInstance();
        for (String name : co.astrada.client.RequiredFields.requiredOf(model)) {
            for (java.lang.reflect.Field f : model.getDeclaredFields()) {
                com.google.gson.annotations.SerializedName n = f.getAnnotation(com.google.gson.annotations.SerializedName.class);
                if (n == null || !n.value().equals(name)) {
                    continue;
                }
                f.setAccessible(true);
                Class<?> t = f.getType();
                Object v;
                if (t == java.util.UUID.class) v = java.util.UUID.randomUUID();
                else if (t == String.class) v = "x";
                else if (t == Integer.class) v = 1;
                else if (t == Boolean.class) v = Boolean.TRUE;
                else if (t == java.net.URI.class) v = java.net.URI.create("https://example.com/hook");
                else if (t == java.util.List.class) v = new java.util.ArrayList<>();
                else if (t == java.util.Set.class) v = new java.util.LinkedHashSet<>();
                else if (t.isEnum()) v = t.getEnumConstants()[0];
                else v = t.getConstructor().newInstance();
                f.set(body, v);
            }
        }
        return body;
    }
}
