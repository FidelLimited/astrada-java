package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.examples.Recipe01ReceiveWebhooks.KeptDelivery;
import co.astrada.examples.Recipe01ReceiveWebhooks.ReceiverStores;
import co.astrada.examples.Recipe01ReceiveWebhooks.TransactionRow;
import co.astrada.examples.Recipe01ReceiveWebhooks.WebhookJob;
import co.astrada.client.webhooks.WebhookTestSigner;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** R1 against signed test deliveries: no API call is made. */
class Recipe01ReceiveWebhooksTest {
    static final String SUBACCOUNT = "00000000-0000-4000-8000-0000000000a1";
    static final String OTHER_SUBACCOUNT = "00000000-0000-4000-8000-0000000000a2";
    // A made-up test secret (the one the SDK's other tests use).
    static final String SECRET = "whsec_" + Base64.getEncoder().encodeToString(
            "standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    static final class Stores implements ReceiverStores {
        final Map<String, String> secrets = new HashMap<>(Map.of(SUBACCOUNT, SECRET));
        final Set<String> seen = new HashSet<>();
        final List<WebhookJob> queued = new ArrayList<>();
        final List<KeptDelivery> kept = new ArrayList<>();
        final List<String> steps = new ArrayList<>();
        boolean queueDown;
        boolean crashBeforeRecording;

        @Override public String secretFor(String subaccountId) { return secrets.get(subaccountId); }
        @Override public boolean seen(String deliveryId) { return seen.contains(deliveryId); }
        @Override public void remember(String deliveryId) {
            if (crashBeforeRecording) {
                throw new IllegalStateException("crashed before recording");
            }
            steps.add("remember " + deliveryId);
            seen.add(deliveryId);
        }
        @Override public void enqueue(WebhookJob job) {
            if (queueDown) {
                throw new IllegalStateException("queue down");
            }
            steps.add("enqueue " + job.event.getId());
            queued.add(job);
        }
        @Override public void keep(KeptDelivery delivery) { kept.add(delivery); }
    }

    /** The recorded transaction, as a transaction.created body. */
    static String transactionBody(String status, String updatedAt) {
        JsonObject transaction = MockApi.recorded("GET_transactions_id.200.json");
        transaction.remove("_embedded");
        if (status != null) {
            transaction.addProperty("status", status);
        }
        if (updatedAt != null) {
            transaction.addProperty("updatedAt", updatedAt);
        }
        return MockApi.GSON.toJson(transaction);
    }

    static Map<String, String> sign(String secret, String body, String type, String id, long secondsAgo) {
        Map<String, String> headers = new HashMap<>(WebhookTestSigner.sign(secret, body, id,
                System.currentTimeMillis() / 1000L - secondsAgo));
        headers.put("webhook-event-type", type);
        return headers;
    }

    static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void verifiesQueuesOnceAndTheWorkerKeepsTheNewest() {
        Stores stores = new Stores();
        String body = transactionBody(null, null);
        Map<String, String> headers = sign(SECRET, body, "transaction.created", "msg_first", 0);

        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        // The same delivery again (a retry keeps its id): answered, not queued twice.
        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        assertEquals(1, stores.queued.size());
        assertEquals(SUBACCOUNT, stores.queued.get(0).subaccountId);
        assertEquals("msg_first", stores.queued.get(0).event.getId());
        assertEquals("transaction.created", stores.queued.get(0).event.getType());

        // The work runs after the answer: the worker stores the transaction...
        Map<String, TransactionRow> table = new HashMap<>();
        Recipe01ReceiveWebhooks.work(stores.queued.get(0), table);
        String id = MockApi.json(body).get("id").getAsString();
        assertEquals("PENDING", table.get(id).status);
        assertEquals(0, new BigDecimal("12.34").compareTo(table.get(id).amount));
        assertEquals("USD", table.get(id).currency);
        // ...a newer update replaces it, and an older one arriving late does not.
        String newer = transactionBody("SETTLED", "2026-11-29T10:00:00.000Z");
        Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(newer), sign(SECRET, newer, "transaction.updated", "msg_newer", 0));
        Recipe01ReceiveWebhooks.work(stores.queued.get(1), table);
        Recipe01ReceiveWebhooks.work(stores.queued.get(0), table);
        assertEquals("SETTLED", table.get(id).status);
    }

    @Test
    void refusesAChangedBodyAWrongSecretOrAStaleTimestamp() {
        Stores stores = new Stores();
        String body = transactionBody(null, null);
        Map<String, String> headers = sign(SECRET, body, "transaction.created", "msg_a", 0);
        String oneByteChanged = body.replace("\"PENDING\"", "\"PENDINH\"");
        assertEquals(400, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(oneByteChanged), headers));
        String other = "whsec_" + Base64.getEncoder().encodeToString(bytes("another made-up secret, 32 bytes"));
        assertEquals(400, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body),
                sign(other, body, "transaction.created", "msg_b", 0)));
        assertEquals(400, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body),
                sign(SECRET, body, "transaction.created", "msg_c", 6 * 60)));
        assertTrue(stores.queued.isEmpty());
        assertTrue(stores.kept.isEmpty());
    }

    @Test
    void keepsASignedBodyThatDoesNotFitItsTypeOrIsNotJson() {
        Stores stores = new Stores();
        String body = transactionBody(null, null);
        // A transaction body sent under the transaction message type.
        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body),
                sign(SECRET, body, "transactionmessage.created", "msg_mismatch", 0)));
        String notJson = "not json";
        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(notJson),
                sign(SECRET, notJson, "transaction.created", "msg_not_json", 0)));
        assertTrue(stores.queued.isEmpty());
        assertEquals(2, stores.kept.size());
        assertEquals(body, new String(stores.kept.get(0).body, StandardCharsets.UTF_8));
        assertEquals("msg_mismatch", stores.kept.get(0).headers.get("webhook-id"));
    }

    @Test
    void unknownSubaccountIs404AndQueueFirstThenRecordSoACrashCannotLoseAnEvent() {
        Stores stores = new Stores();
        String body = transactionBody(null, null);
        Map<String, String> headers = sign(SECRET, body, "transaction.created", "msg_retry", 0);
        assertEquals(404, Recipe01ReceiveWebhooks.receiveDelivery(stores, OTHER_SUBACCOUNT, bytes(body), headers));
        // The queue is down: nothing is recorded, so the retry is queued.
        stores.queueDown = true;
        assertThrows(IllegalStateException.class,
                () -> Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        assertEquals(List.of(), stores.steps);
        stores.queueDown = false;
        // A crash between the two steps (recording fails after the job is queued). The retry is
        // queued again: a duplicate job, never a lost one.
        stores.crashBeforeRecording = true;
        assertThrows(IllegalStateException.class,
                () -> Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        stores.crashBeforeRecording = false;
        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        assertEquals(List.of("enqueue msg_retry", "enqueue msg_retry", "remember msg_retry"), stores.steps);
        // Recorded now: a further retry is answered and not queued.
        assertEquals(204, Recipe01ReceiveWebhooks.receiveDelivery(stores, SUBACCOUNT, bytes(body), headers));
        assertEquals(2, stores.queued.size());
    }

    @Test
    void theHttpEndpoint() throws Exception {
        Stores stores = new Stores();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", Recipe01ReceiveWebhooks.webhookEndpoint(stores));
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        HttpClient http = HttpClient.newHttpClient();
        try {
            String body = transactionBody(null, null);
            Map<String, String> headers = sign(SECRET, body, "transaction.created", "msg_http", 0);
            String path = "/astrada/webhooks/" + SUBACCOUNT;
            assertEquals(204, post(http, base + path, body, headers));
            assertEquals(400, post(http, base + path, body + " ", headers));
            assertEquals(404, post(http, base + "/somewhere/else", body, headers));
            // A body over the cap is refused before its signature is checked; nothing is queued.
            assertEquals(413, post(http, base + path, "x".repeat(Recipe01ReceiveWebhooks.MAX_BODY_BYTES + 1), headers));
            assertEquals(1, stores.queued.size());
            stores.queueDown = true;
            assertEquals(500, post(http, base + path, body, sign(SECRET, body, "transaction.created", "msg_http_2", 0)));
            assertEquals(1, stores.queued.size());
        } finally {
            server.stop(0);
        }
    }

    static int post(HttpClient http, String url, String body, Map<String, String> headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).POST(HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(request::header);
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
