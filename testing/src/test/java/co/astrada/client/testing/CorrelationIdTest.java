package co.astrada.client.testing;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.NotFoundException;
import co.astrada.client.http.CorrelationId;
import co.astrada.client.resources.ListSubaccountsRequest;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Every call sends {@code x-correlation-id}: a new UUID per call, the same on that call's retries
 * and its resend after a 401, or the caller's own id. Every error carries it and the API's request
 * id ({@code x-amzn-requestid}), and its message ends with both. Hand-written.
 */
class CorrelationIdTest {
    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private WireMockServer server;
    private ApiClient client;

    @BeforeEach
    void start() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        AstradaMock.register(server);
        // The SDK's default retries (AstradaMock.client turns them off).
        client = Astrada.builder().sandboxBaseUrl(server.baseUrl())
                .credentials("mock-account", "mock-client", "mock-secret").build();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private List<LoggedRequest> sent(String path) {
        return server.findAll(getRequestedFor(urlPathEqualTo(path)));
    }

    @Test
    void everyCallSendsANewCorrelationId() {
        client.subaccounts().list();
        client.subaccounts().list();
        List<LoggedRequest> calls = sent("/subaccounts");
        assertEquals(2, calls.size());
        String first = calls.get(0).getHeader("x-correlation-id");
        String second = calls.get(1).getHeader("x-correlation-id");
        assertTrue(first != null && first.matches(UUID_PATTERN), String.valueOf(first));
        assertTrue(second != null && second.matches(UUID_PATTERN), String.valueOf(second));
        assertTrue(!first.equals(second), "a new id per call");
    }

    @Test
    void aCallersOwnIdInAnyLetterCaseIsNeverReplaced() {
        // A default header named in another case: the request keeps it and gets no second id.
        client.addDefaultHeader("X-Correlation-ID", "callers-trace-1");
        client.subaccounts().list();
        List<LoggedRequest> calls = sent("/subaccounts");
        assertEquals(1, calls.size());
        assertEquals("callers-trace-1", calls.get(0).getHeader("x-correlation-id"));
        assertEquals(1, calls.get(0).getHeaders().getHeader("x-correlation-id").values().size());
    }

    @Test
    void aRetriedCallKeepsItsCorrelationId() {
        UUID id = UUID.randomUUID();
        String path = "/subaccounts/" + id;
        server.stubFor(get(urlEqualTo(path)).inScenario("retry").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(503).withHeader("Retry-After", "0")).willSetStateTo("unauthorized"));
        server.stubFor(get(urlEqualTo(path)).inScenario("retry").whenScenarioStateIs("unauthorized")
                .willReturn(aResponse().withStatus(401)).willSetStateTo("ok"));
        server.stubFor(get(urlEqualTo(path)).inScenario("retry").whenScenarioStateIs("ok")
                .willReturn(aResponse().withStatus(404).withHeader("Content-Type", "application/json")
                        .withHeader("x-amzn-requestid", "req-1").withBody("{\"title\":\"Not Found\"}")));

        assertThrows(NotFoundException.class, () -> client.subaccounts().get(id));

        List<LoggedRequest> calls = sent(path);
        assertEquals(3, calls.size(), "503, then the resend after a 401, then the answer");
        String correlationId = calls.get(0).getHeader("x-correlation-id");
        for (LoggedRequest r : calls) {
            assertEquals(correlationId, r.getHeader("x-correlation-id"));
        }
    }

    @Test
    void theCallersIdIsSent() {
        client.subaccounts().list(ListSubaccountsRequest.builder().limit(2).correlationId("order-42").build());
        assertEquals("order-42", sent("/subaccounts").get(0).getHeader("x-correlation-id"));

        UUID id = UUID.randomUUID();
        CorrelationId.with("trace-7", () -> client.subaccounts().get(id));
        assertEquals("trace-7", sent("/subaccounts/" + id).get(0).getHeader("x-correlation-id"));
    }

    @Test
    void anErrorCarriesBothIdsAndEndsItsMessageWithThem() {
        UUID id = UUID.randomUUID();
        AstradaMock.override(server, "GetSubaccount", aResponse().withStatus(404)
                .withHeader("Content-Type", "application/problem+json")
                .withHeader("x-amzn-requestid", "5d3c1b2a-req")
                .withBody("{\"title\":\"Not Found\",\"detail\":\"Subaccount not found\"}"));

        NotFoundException e = assertThrows(NotFoundException.class, () -> client.subaccounts().get(id));

        String sentId = sent("/subaccounts/" + id).get(0).getHeader("x-correlation-id");
        assertEquals(sentId, e.getCorrelationId());
        assertEquals("5d3c1b2a-req", e.getRequestId());
        assertTrue(e.getMessage().endsWith("Request id: 5d3c1b2a-req (correlation id " + sentId + ")"), e.getMessage());
    }

    @Test
    void anErrorWithoutAResponseStillCarriesTheCorrelationId() {
        server.stop();
        co.astrada.client.AstradaConnectionException e = assertThrows(co.astrada.client.AstradaConnectionException.class,
                () -> client.subaccounts().list(ListSubaccountsRequest.builder().correlationId("order-43").build()));
        assertEquals("order-43", e.getCorrelationId());
        assertNull(e.getRequestId());
        assertTrue(e.getMessage().endsWith("Request id: none (correlation id order-43)"), e.getMessage());
    }
}
