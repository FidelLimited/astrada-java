package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.api.BankLinksApi;
import co.astrada.client.api.CardApi;
import co.astrada.client.api.CardSubscriptionApi;
import co.astrada.client.api.EnrollmentLinksApi;
import co.astrada.client.api.SubaccountsApi;
import co.astrada.client.api.TransactionMessagesApi;
import co.astrada.client.api.TransactionsApi;
import co.astrada.client.api.WebhooksApi;
import co.astrada.client.model.EnrollmentLinkCreateParams;
import co.astrada.client.model.SimulateTransactionRequest;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.model.ValidationProblem;
import co.astrada.client.model.ValidationProblemItem;
import co.astrada.client.model.WebhookCreateParams;
import co.astrada.client.model.WebhookList;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Real API responses (recorded from sandbox on 2026-11-28, scrubbed; api-spec test/recorded/) answer the SDK's own
 * calls from a local server, so the generated readers parse what the API really sends. The other tests answer with
 * bodies built from the API definition, so a server that disagrees with the definition passes them:
 * GET /transaction-messages/{id} sent {@code _links.self} as a bare string, and 2.0.0 failed on every call.
 */
class RecordedResponsesTest {
    interface Call { Object run(ApiClient client) throws Exception; }

    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final Map<String, Call> CALLS = new LinkedHashMap<>();
    static {
        CALLS.put("GET_subaccounts.200.json", c -> c.subaccounts().list(co.astrada.client.resources.ListSubaccountsRequest.builder().limit(2).build()));
        CALLS.put("GET_subaccounts_id.200.json", c -> c.subaccounts().get(ID));
        CALLS.put("GET_card-subscriptions.200.json", c -> c.cardSubscriptions().list());
        CALLS.put("GET_cards_id.200.json", c -> c.cards().get(ID));
        CALLS.put("POST_webhooks.201.json", c -> c.webhooks().create(new WebhookCreateParams().url(URI.create("https://example.com"))
                .addEventTypesItem(WebhookCreateParams.EventTypesEnum.fromValue("transaction.created")).subaccountId(ID)));
        CALLS.put("GET_webhooks.200.json", c -> c.webhooks().list());
        CALLS.put("GET_webhooks_id.200.json", c -> c.webhooks().get(ID));
        CALLS.put("POST_enrollment-links.201.json", c -> c.enrollmentLinks().create(new EnrollmentLinkCreateParams().subaccountId(ID)
                .kind(EnrollmentLinkCreateParams.KindEnum.fromValue("cardholder"))));
        CALLS.put("GET_enrollment-links_id.200.json", c -> c.enrollmentLinks().get(ID));
        CALLS.put("POST_enrollment-links_id_revoke.200.json", c -> c.enrollmentLinks().revoke(ID));
        CALLS.put("GET_transactions.200.json", c -> c.transactions().list());
        CALLS.put("GET_transactions_id.200.json", c -> c.transactions().get(ID));
        CALLS.put("GET_transaction-messages_id.200.json", c -> c.transactionMessages().get(ID));
        CALLS.put("POST_simulate_transactions.202.json", c -> c.sandbox().simulateTransaction(new SimulateTransactionRequest().cardId(ID)
                .type(SimulateTransactionRequest.TypeEnum.fromValue("authorization")).amount(100)));
        CALLS.put("GET_bank-links.200.json", c -> c.bankLinks().list(co.astrada.client.resources.ListBankLinksRequest.builder().subaccountId(ID).build()));
    }

    /** Recordings of refusals: the call must throw an ApiException with the recorded status. */
    private static final Map<String, Call> ERRORS = new LinkedHashMap<>();
    static {
        ERRORS.put("GET_subaccounts_id.404.json", c -> c.subaccounts().get(ID));
        ERRORS.put("POST_webhooks.400.json", c -> c.webhooks().create(new WebhookCreateParams().url(URI.create("not-a-url"))
                .addEventTypesItem(WebhookCreateParams.EventTypesEnum.fromValue("transaction.created")).subaccountId(ID)));
    }

    private MockWebServer server;

    @BeforeEach
    void start() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void stop() throws IOException {
        server.shutdown();
    }

    private static JsonObject recording(String name) throws IOException {
        try (InputStream in = RecordedResponsesTest.class.getResourceAsStream("/recorded/" + name)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** A client on the local server (marked as a sandbox stand-in) whose one call gets the recording. */
    private ApiClient answering(String name) throws IOException {
        JsonObject rec = recording(name);
        server.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
                .setBody("{\"access_token\":\"t\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
        MockResponse answer = new MockResponse().setResponseCode(rec.get("status").getAsInt()).setHeader("Content-Type", "application/hal+json");
        if (!rec.get("body").isJsonNull()) {
            answer.setBody(rec.get("body").toString());
        }
        server.enqueue(answer);
        return Astrada.builder().sandboxBaseUrl(server.url("/").toString()).credentials("a", "b", "c").maxRetries(0).build();
    }

    /**
     * The file names in /recorded/ on the test classpath. Paths.get(URI) needs the test resources as a
     * directory on disk (as under Surefire); inside a jar it throws FileSystemNotFoundException.
     */
    private static List<String> recordingNames() throws Exception {
        URL dir = RecordedResponsesTest.class.getResource("/recorded/");
        assertNotNull(dir, "/recorded/ is not on the test classpath");
        try (Stream<Path> files = Files.list(Paths.get(dir.toURI()))) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json")).sorted()
                    .collect(Collectors.toList());
        }
    }

    @Test
    void everyRecordingHasACall() throws Exception {
        List<String> names = recordingNames();
        List<String> unused = new ArrayList<>();
        for (String name : names) {
            if (!CALLS.containsKey(name) && !ERRORS.containsKey(name)) {
                unused.add(name);
            }
        }
        assertTrue(unused.isEmpty(), "recordings no call reads (add them to CALLS or ERRORS): " + unused);
        List<String> missing = new ArrayList<>(CALLS.keySet());
        missing.addAll(ERRORS.keySet());
        missing.removeAll(names);
        assertTrue(missing.isEmpty(), "calls whose recording is gone: " + missing);
    }

    @Test
    void readsEveryRecording() throws Exception {
        for (Map.Entry<String, Call> call : CALLS.entrySet()) {
            assertNotNull(call.getValue().run(answering(call.getKey())), call.getKey());
        }
    }

    @Test
    void everyRecordedRefusalThrowsWithItsStatus() throws Exception {
        for (Map.Entry<String, Call> call : ERRORS.entrySet()) {
            int status = recording(call.getKey()).get("status").getAsInt();
            ApiClient client = answering(call.getKey());
            ApiException e = assertThrows(ApiException.class, () -> call.getValue().run(client), call.getKey());
            assertEquals(status, e.getStatus(), call.getKey());
        }
    }

    @Test
    void aRecordedValidationErrorKeepsItsItems() throws Exception {
        String name = "POST_webhooks.400.json";
        ApiClient client = answering(name);
        ApiException e = assertThrows(ApiException.class, () -> ERRORS.get(name).run(client));
        assertEquals(400, e.getStatus());
        assertEquals("Bad Request", e.getTitle());
        assertEquals("Request parameters are invalid", e.getDetail());
        assertNull(e.getCode(), "this refusal sends no code");
        ValidationProblem problem = e.getErrorBody(ValidationProblem.class);
        assertNotNull(problem);
        assertEquals(1, problem.getErrors().size());
        ValidationProblemItem item = problem.getErrors().get(0);
        assertEquals("Invalid Parameter", item.getTitle());
        assertEquals("Must be a valid URL", item.getDetail());
        // Read from the item's JSON: `instance` is an extra field until the spec declares it
        // (api-spec #706), then a typed field. Either way it must survive.
        assertEquals("/url", JsonParser.parseString(item.toJson()).getAsJsonObject().get("instance").getAsString());
    }

    @Test
    void aLinkSentAsABarePathIsReadAsItsHref() throws Exception {
        String name = "GET_transaction-messages_id.200.json";
        TransactionMessage message = (TransactionMessage) CALLS.get(name).run(answering(name));
        assertTrue(message.getLinks().getSelf().getHref().startsWith("/transaction-messages/"));
    }

    @Test
    void aLinkSentAsABarePathReadsInStrictModeToo() throws Exception {
        // The real GET /transaction-messages/{id} sends _links.self as a bare string; strict mode must
        // read it, not refuse it (TS 3.0.2 strict threw here).
        String name = "GET_transaction-messages_id.200.json";
        answering(name);
        ApiClient strict = Astrada.builder().sandboxBaseUrl(server.url("/").toString()).credentials("a", "b", "c")
                .maxRetries(0).strict(true).build();
        TransactionMessage message = (TransactionMessage) CALLS.get(name).run(strict);
        assertTrue(message.getLinks().getSelf().getHref().startsWith("/transaction-messages/"));
    }

    @Test
    void aBareStringIsStillRefusedByAModelWithoutHref() {
        // The model's own check refuses it: getAsJsonObject() on a string, which Gson wraps.
        JsonSyntaxException e = assertThrows(JsonSyntaxException.class, () -> JSON.deserialize("\"/subaccounts/1\"", Subaccount.class));
        assertTrue(e.getCause() instanceof IllegalStateException, String.valueOf(e.getCause()));
        assertTrue(e.getCause().getMessage().contains("JSON Object"), e.getCause().getMessage());
    }

    @Test
    void theWebhookListHasItsItems() throws Exception {
        String name = "GET_webhooks.200.json";
        assertFalse(((co.astrada.client.resources.Page<?>) CALLS.get(name).run(answering(name))).getItems().isEmpty());
    }

    @Test
    void errorsKeepTheirStatusAndCode() throws Exception {
        ApiClient client = answering("GET_subaccounts_id.404.json");
        ApiException notFound = assertThrows(ApiException.class, () -> ERRORS.get("GET_subaccounts_id.404.json").run(client));
        assertEquals(404, notFound.getStatus());
        ApiException refusal = new ApiException(409, null, "{\"title\":\"Conflict\",\"errorCode\":\"CARD_ENROLLMENT_OFF\"}");
        assertEquals("CARD_ENROLLMENT_OFF", refusal.getCode());
    }
}
