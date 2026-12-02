package co.astrada.client.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ApiClient;
import co.astrada.client.ApiException;
import co.astrada.client.Astrada;
import co.astrada.client.AstradaConnectionException;
import co.astrada.client.AstradaException;
import co.astrada.client.BadRequestException;
import co.astrada.client.ConflictException;
import co.astrada.client.ForbiddenException;
import co.astrada.client.IdempotencyKeyReusedException;
import co.astrada.client.NotFoundException;
import co.astrada.client.Pair;
import co.astrada.client.RateLimitException;
import co.astrada.client.ServerException;
import co.astrada.client.UnauthorizedException;
import co.astrada.client.UnprocessableEntityException;
import co.astrada.client.Version;
import co.astrada.client.model.Card;
import co.astrada.client.model.NetworkBulkEnrollmentCreateParams;
import co.astrada.client.model.NetworkBulkEnrollmentSummary;
import co.astrada.client.model.NetworkBulkFeedCreateVisa;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.Transaction;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The 3.0 client layer against a local server: namespaces, request builders, pages, typed errors,
 * oneOf bodies and answers, the User-Agent and the shared retry scenarios. Hand-written.
 */
class ClientLayerTest {
    private static final String TOKEN = "{\"access_token\":\"token-1\",\"token_type\":\"Bearer\",\"expires_in\":300}";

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

    private ApiClient client(int retries) {
        return Astrada.builder()
                .baseUrl(server.url("/").toString())
                .credentials("acct-1", "client-1", "secret-1")
                .maxRetries(retries)
                .build();
    }

    private static MockResponse json(int status, String body) {
        return new MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body);
    }

    private static String subaccount(String id) {
        return "{\"_links\":{\"self\":{\"href\":\"/subaccounts/" + id + "\"}},\"accountId\":\"" + UUID.randomUUID()
                + "\",\"id\":\"" + id + "\",\"name\":\"Shop\",\"createdAt\":\"2026-01-01T00:00:00Z\","
                + "\"updatedAt\":\"2026-01-01T00:00:00Z\",\"configurations\":{}}";
    }

    private static String subaccountPage(String id, String next) {
        String nextLink = next == null ? "" : ",\"next\":{\"href\":\"/subaccounts?cursor=" + next + "&limit=1\"}";
        return "{\"_embedded\":{\"subaccounts\":[" + subaccount(id) + "]},\"_links\":{\"self\":{\"href\":\"/subaccounts\"}"
                + nextLink + "}}";
    }

    private RecordedRequest takeApiRequest() throws InterruptedException {
        while (true) {
            RecordedRequest r = server.takeRequest(5, TimeUnit.SECONDS);
            if (r == null || !r.getPath().contains("openid-connect")) {
                return r;
            }
        }
    }

    // C1, C4: one page shape; a request builder, the cursor from the response, never a URL.
    @Test
    void aListReturnsAPageWithItemsHasMoreAndTheNextCursor() throws Exception {
        String a = UUID.randomUUID().toString();
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, subaccountPage(a, "c2")));
        ApiClient client = client(0);

        Page<Subaccount> page = client.subaccounts().list(ListSubaccountsRequest.builder().limit(1).build());

        assertEquals(1, page.getItems().size());
        assertEquals(a, page.getItems().get(0).getId().toString());
        assertTrue(page.hasMore());
        assertEquals("c2", page.getNextCursor());
        assertNull(page.getNextOffset());
        RecordedRequest sent = takeApiRequest();
        assertEquals("/subaccounts?limit=1", sent.getPath());
    }

    // C1: listAll walks every page by cursor.
    @Test
    void listAllWalksEveryPage() throws Exception {
        String a = UUID.randomUUID().toString();
        String b = UUID.randomUUID().toString();
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, subaccountPage(a, "c2")));
        server.enqueue(json(200, subaccountPage(b, null)));
        ApiClient client = client(0);

        List<String> ids = new ArrayList<>();
        for (Subaccount s : client.subaccounts().listAll(ListSubaccountsRequest.builder().limit(1).build())) {
            ids.add(s.getId().toString());
        }

        assertEquals(List.of(a, b), ids);
        assertEquals("/subaccounts?limit=1", takeApiRequest().getPath());
        assertEquals("/subaccounts?cursor=c2&limit=1", takeApiRequest().getPath());
    }

    // listAll stops when the API hands back a cursor it already gave, even on a page with items.
    @Test
    void listAllStopsOnARepeatedCursor() throws Exception {
        String a = UUID.randomUUID().toString();
        String b = UUID.randomUUID().toString();
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, subaccountPage(a, "c1")));
        server.enqueue(json(200, subaccountPage(b, "c1"))); // the same cursor again, with an item
        ApiClient client = client(0);
        List<String> ids = new ArrayList<>();
        for (Subaccount s : client.subaccounts().listAll(ListSubaccountsRequest.builder().limit(1).build())) {
            ids.add(s.getId().toString());
        }
        assertEquals(List.of(a, b), ids);
        assertEquals(3, server.getRequestCount(), "the login and two pages, then it stops");

        // A cycle (c1, then c2, then c1 again) stops too, after the third page.
        server.enqueue(json(200, subaccountPage(a, "c1")));
        server.enqueue(json(200, subaccountPage(b, "c2")));
        server.enqueue(json(200, subaccountPage(a, "c1")));
        int count = 0;
        for (Subaccount s : client.subaccounts().listAll(ListSubaccountsRequest.builder().limit(1).build())) {
            count++;
        }
        assertEquals(3, count);
        assertEquals(6, server.getRequestCount());
    }

    // C1, C17: an offset list (cards) pages by offset; filters are named, not positional.
    @Test
    void anOffsetListPagesByOffsetWithNamedFilters() throws Exception {
        UUID feed = UUID.randomUUID();
        String card = "{\"_links\":{\"self\":{\"href\":\"/cards/x\"}},\"id\":\"" + UUID.randomUUID() + "\","
                + "\"accountId\":\"" + UUID.randomUUID() + "\",\"subaccountId\":\"" + UUID.randomUUID() + "\","
                + "\"network\":\"VISA\",\"last4digits\":\"4242\",\"country\":\"USA\",\"expiryMonth\":12,\"expiryYear\":2030,"
                + "\"createdAt\":\"2026-01-01T00:00:00Z\",\"updatedAt\":\"2026-01-01T00:00:00Z\"}";
        String first = "{\"_embedded\":{\"cards\":[" + card + "]},\"_links\":{\"self\":{\"href\":\"/cards\"},"
                + "\"next\":{\"href\":\"/cards?offset=1&limit=1\"}},\"totalItems\":2}";
        String last = "{\"_embedded\":{\"cards\":[" + card + "]},\"_links\":{\"self\":{\"href\":\"/cards\"}},\"totalItems\":2}";
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, first));
        server.enqueue(json(200, last));
        ApiClient client = client(0);

        int count = 0;
        for (Card c : client.cards().listAll(ListCardsRequest.builder().networkBulkFeedId(feed).limit(1).build())) {
            count++;
        }
        server.enqueue(json(200, first));
        Page<Card> page = client.cards().list(ListCardsRequest.builder().networkBulkFeedId(feed).limit(1).build());
        // One rule for every list: the next cursor is set while there is more; here it is the offset.
        assertTrue(page.hasMore());
        assertEquals("1", page.getNextCursor());
        assertEquals(Integer.valueOf(1), page.getNextOffset());
        assertEquals(Integer.valueOf(1), ListCardsRequest.builder().cursor(page.getNextCursor()).build().getOffset());

        assertEquals(2, count);
        assertEquals("/cards?networkBulkFeedId=" + feed + "&limit=1", takeApiRequest().getPath());
        assertEquals("/cards?networkBulkFeedId=" + feed + "&limit=1&offset=1", takeApiRequest().getPath());
    }

    // C4, C17: no method of the layer takes a nullable argument by position.
    @Test
    void noLayerMethodTakesANullableArgumentByPosition() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (Method ns : co.astrada.client.AstradaResources.class.getDeclaredMethods()) {
            if (!Modifier.isPublic(ns.getModifiers())) {
                continue;
            }
            for (Method m : ns.getReturnType().getDeclaredMethods()) {
                if (!Modifier.isPublic(m.getModifiers())) {
                    continue;
                }
                // Allowed by position: a request, an id (UUID or a String id), a body model.
                for (Class<?> p : m.getParameterTypes()) {
                    boolean ok = p.getSimpleName().endsWith("Request") || p == UUID.class
                            || p.getPackage().getName().equals("co.astrada.client.model") || p == String.class;
                    if (!ok) {
                        offenders.add(ns.getName() + "()." + m.getName() + "(" + p.getSimpleName() + ")");
                    }
                }
                if (m.getParameterCount() > 3) {
                    offenders.add(ns.getName() + "()." + m.getName() + " has " + m.getParameterCount() + " arguments");
                }
            }
        }
        assertEquals(List.of(), offenders);
        // A required filter is checked when the request is built.
        assertThrows(NullPointerException.class, () -> ListCardVerificationsRequest.builder().build());
    }

    // C2: the namespaces are the vocabulary's plural names.
    @Test
    void theClientHasOneNamespacePerArea() {
        ApiClient client = client(0);
        assertSame(client.subaccounts(), client.subaccounts());
        assertTrue(client.cardSubscriptions() instanceof CardSubscriptionsResource);
        assertTrue(client.bankLinks() instanceof BankLinksResource);
        assertTrue(client.enrollmentMethods() instanceof EnrollmentMethodsResource);
    }

    // C13: User-Agent astrada-java/<version>.
    @Test
    void sendsTheVersionedUserAgent() throws Exception {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, subaccount(UUID.randomUUID().toString())));
        client(0).subaccounts().get(UUID.randomUUID());
        String ua = takeApiRequest().getHeader("User-Agent");
        assertEquals("astrada-java/" + Version.SDK_VERSION, ua);
        assertTrue(ua.matches("astrada-java/\\d+\\.\\d+\\.\\d+.*"), ua);
    }

    // C14: one exception class per status, with the shared field names.
    @Test
    void eachErrorStatusHasItsOwnExceptionWithTheSharedFields() throws Exception {
        Object[][] cases = {
            {400, BadRequestException.class}, {401, UnauthorizedException.class}, {403, ForbiddenException.class},
            {404, NotFoundException.class}, {409, ConflictException.class},
            {422, UnprocessableEntityException.class}, {429, RateLimitException.class}, {503, ServerException.class},
        };
        for (Object[] c : cases) {
            int status = (Integer) c[0];
            server.enqueue(json(200, TOKEN));
            if (status == 401) {
                server.enqueue(json(401, "{}")); // the SDK logs in again once, then gives up
                server.enqueue(json(200, TOKEN));
            }
            server.enqueue(json(status, "{\"title\":\"T\",\"detail\":\"D\",\"code\":\"C_" + status + "\","
                    + "\"errors\":[{\"instance\":\"/name\",\"title\":\"x\",\"detail\":\"too long\"}]}")
                    .setHeader("Retry-After", "7"));
            AstradaException e = assertThrows(AstradaException.class, () -> client(0).subaccounts().get(UUID.randomUUID()));
            assertEquals(c[1], e.getClass(), "status " + status);
            assertTrue(e instanceof ApiException);
            assertEquals(status, e.getStatus());
            assertEquals("C_" + status, e.getCode());
            assertEquals("T", e.getTitle());
            assertEquals("D", e.getDetail());
            assertEquals("/name", e.getItems().get(0).getInstance());
            assertTrue(e.getRaw().contains("C_" + status));
            assertEquals(Duration.ofSeconds(7), e.getRetryAfter().orElseThrow());
        }
    }

    @Test
    void errorCodeIsReadFromErrorCodeToo() {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(409, "{\"errorCode\":\"ALREADY\"}"));
        ConflictException e = assertThrows(ConflictException.class, () -> client(0).subaccounts().get(UUID.randomUUID()));
        assertEquals("ALREADY", e.getCode());
        assertFalse(e.getRetryAfter().isPresent());
    }

    @Test
    void noResponseIsAConnectionException() throws Exception {
        ApiClient client = client(0);
        server.shutdown();
        AstradaConnectionException e = assertThrows(AstradaConnectionException.class,
                () -> client.subaccounts().get(UUID.randomUUID()));
        assertEquals(0, e.getStatus());
    }

    // C9: the shared scenarios. 401 then 200 logs in again once; 429 with Retry-After, 503 and
    // 408 are retried on a GET.
    @Test
    void sharedRetryScenarios() throws Exception {
        String id = UUID.randomUUID().toString();
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(401, "{}"));
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, subaccount(id)));
        assertEquals(id, client(2).subaccounts().get(UUID.fromString(id)).getId().toString());
        assertEquals(4, server.getRequestCount());

        for (MockResponse first : new MockResponse[] {
            json(429, "{}").setHeader("Retry-After", "0"), json(503, "{}"), json(408, "{}")}) {
            server.enqueue(json(200, TOKEN));
            server.enqueue(first);
            server.enqueue(json(200, subaccount(id)));
            assertEquals(id, client(2).subaccounts().get(UUID.fromString(id)).getId().toString());
        }
    }

    // C9, C15: a create whose operation does not declare Idempotency-Key is sent once. The create
    // is made up here (POST /things, built as a generated API class builds its calls, outside
    // Idempotency.declared): a real create can gain the header in the API definition (api-spec
    // #714 adds it to every public create), and is then retried under its key.
    @Test
    void aCreateWithoutAnIdempotencyKeyIsNotRetried() throws Exception {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(503, "{}"));
        server.enqueue(json(201, "{}"));
        ApiClient client = client(2);
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("Accept", "application/json");
        headers.put("Content-Type", "application/json");
        okhttp3.Call call = client.buildCall(null, "/things", "POST", new ArrayList<Pair>(), new ArrayList<Pair>(),
                Collections.singletonMap("name", "n"), headers, new HashMap<String, String>(),
                new HashMap<String, Object>(), new String[] {}, null);
        assertThrows(ServerException.class, () -> client.execute(call));
        RecordedRequest create = takeApiRequest();
        assertEquals("/things", create.getPath());
        assertEquals("POST", create.getMethod());
        assertNull(create.getHeader("Idempotency-Key"));
        assertNull(server.takeRequest(200, TimeUnit.MILLISECONDS));
    }

    // C15: the ...WithResponse variant tells a replayed result.
    @Test
    void aResponseSaysWhetherItWasReplayed() throws Exception {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(201, subaccount(UUID.randomUUID().toString())).setHeader("Idempotent-Replayed", "true"));
        Response<Subaccount> response = client(0).subaccounts().createWithResponse(filled(co.astrada.client.model.SubaccountCreateParams.class));
        assertEquals(201, response.getStatus());
        assertTrue(response.isIdempotentReplayed());
        assertTrue(response.getData() instanceof Subaccount);
    }

    @Test
    void aReusedIdempotencyKeyIsANamedError() {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(422, "{\"code\":\"IDEMPOTENCY_KEY_REUSED\",\"detail\":\"different body\"}"));
        IdempotencyKeyReusedException e = assertThrows(IdempotencyKeyReusedException.class,
                () -> client(2).subaccounts().create(filled(co.astrada.client.model.SubaccountCreateParams.class)));
        assertEquals(422, e.getStatus());
        assertEquals(2, server.getRequestCount(), "never retried");
    }

    // C16: a oneOf body takes its shape directly; a oneOf answer is a tagged value.
    @Test
    void oneOfBodiesAndAnswersNeedNoWrapper() throws Exception {
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(201, "{\"id\":\"" + UUID.randomUUID() + "\"}"));
        ApiClient client = client(0);
        NetworkBulkFeedCreateVisa visa = filled(NetworkBulkFeedCreateVisa.class);
        visa.setNetwork(NetworkBulkFeedCreateVisa.NetworkEnum.VISA);
        try {
            client.networkBulkFeeds().create(visa);
        } catch (RuntimeException ignored) {
            // The answer here is not a whole feed; the request is what this test checks.
        }
        RecordedRequest sent = takeApiRequest();
        assertTrue(sent.getBody().readUtf8().contains("\"network\":\"VISA\""));

        String summary = "{\"id\":\"" + UUID.randomUUID() + "\",\"alreadyOpen\":true,\"requestId\":null,"
                + "\"subaccountId\":\"" + UUID.randomUUID() + "\",\"network\":\"VISA\",\"state\":\"open\","
                + "\"networkBulkFeedId\":\"" + UUID.randomUUID() + "\",\"createdAt\":\"2026-01-01T00:00:00Z\","
                + "\"_links\":{\"self\":{\"href\":\"/network-bulk-enrollments/x\"}}}";
        server.enqueue(json(200, summary));
        NetworkBulkEnrollmentCreated created = client.networkBulkEnrollments().create(filled(NetworkBulkEnrollmentCreateParams.class));
        assertEquals(NetworkBulkEnrollmentCreated.Kind.NETWORK_BULK_ENROLLMENT_SUMMARY, created.getKind());
        assertTrue(created.getValue() instanceof NetworkBulkEnrollmentSummary);
        assertNull(created.getNetworkBulkEnrollment());
    }

    // A response missing a required field: read with the field null by default; refused when strict.
    @Test
    void aMissingRequiredFieldIsNullUnlessStrict() throws Exception {
        String noName = "{\"_links\":{\"self\":{\"href\":\"/subaccounts/x\"}},\"accountId\":\"" + UUID.randomUUID()
                + "\",\"id\":\"" + UUID.randomUUID() + "\",\"createdAt\":\"2026-01-01T00:00:00Z\","
                + "\"updatedAt\":\"2026-01-01T00:00:00Z\",\"configurations\":{}}";
        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, noName));
        assertNull(client(0).subaccounts().get(UUID.randomUUID()).getName());

        server.enqueue(json(200, TOKEN));
        server.enqueue(json(200, noName));
        ApiClient strict = Astrada.builder().baseUrl(server.url("/").toString())
                .credentials("acct-1", "client-1", "secret-1").maxRetries(0).strict(true).build();
        ApiException e = assertThrows(ApiException.class, () -> strict.subaccounts().get(UUID.randomUUID()));
        assertTrue(e.getCause() instanceof co.astrada.client.FieldPathException, String.valueOf(e.getCause()));
        assertEquals("name", ((co.astrada.client.FieldPathException) e.getCause()).getPath());
    }

    // C7: money is BigDecimal and exact.
    @Test
    void moneyIsExact() throws Exception {
        assertEquals(BigDecimal.class, Transaction.class.getMethod("getTransactionHoldAmount").getReturnType());
        assertEquals(BigDecimal.class, Transaction.class.getMethod("getTransactionSettledAmount").getReturnType());
        assertEquals(BigDecimal.class, Transaction.class.getMethod("getCardholderBillingHoldAmount").getReturnType());
        assertEquals(BigDecimal.class, Transaction.class.getMethod("getCardholderBillingSettledAmount").getReturnType());
        List<String> notDecimal = new ArrayList<>();
        for (java.io.File f : new java.io.File("src/main/java/co/astrada/client/model").listFiles()) {
            String src = new String(java.nio.file.Files.readAllBytes(f.toPath()));
            if (src.matches("(?s).*private (Double|Float) \\w+;.*")) {
                notDecimal.add(f.getName());
            }
        }
        assertEquals(List.of(), notDecimal, "every decimal field is BigDecimal");
        Transaction t = new Transaction().transactionHoldAmount(new BigDecimal("0.1"))
                .transactionSettledAmount(new BigDecimal("0.2"));
        assertEquals(new BigDecimal("0.3"), t.getTransactionHoldAmount().add(t.getTransactionSettledAmount()));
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
