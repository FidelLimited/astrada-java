/*
 * Recipe 1: receive Astrada webhooks, check they come from Astrada, and skip repeats.
 *
 * An HTTP endpoint for webhook deliveries. Each delivery is checked against the secret of the
 * webhook it was sent for, put on your queue unless its delivery id was seen before, recorded by
 * that id, and answered with 204 straight away. A worker takes the events off the queue and does
 * the work after the answer.
 *
 * Scopes: none. Receiving a delivery makes no API call. (Registering the webhook needs
 * webhooks:write: see Recipe02RegisterWebhookPerSubaccount.)
 * Environment: sandbox or production. A delivery does not say which; the secret it was signed with
 * does, so use the secrets of the environment you registered in.
 *
 * Run it:  java co.astrada.examples.Recipe01ReceiveWebhooks (with astrada-java on the classpath)
 * Needs:   PORT (default 3000). The demo reads the webhook secrets from .astrada-webhooks.json, the
 *          file recipe 2's demo writes; your app reads them from where it saved them. No API
 *          credentials: checking a delivery needs only its webhook's secret.
 */
package co.astrada.examples;

import co.astrada.client.model.Transaction;
import co.astrada.client.webhooks.WebhookEvent;
import co.astrada.client.webhooks.WebhookVerifier;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Recipe01ReceiveWebhooks {
    private Recipe01ReceiveWebhooks() {}

    // cookbook:start job-types
    /** One verified event, as it waits on your queue. */
    public static final class WebhookJob {
        public final String subaccountId;
        public final WebhookEvent event;

        public WebhookJob(String subaccountId, WebhookEvent event) {
            this.subaccountId = subaccountId;
            this.event = event;
        }
    }

    /** A delivery signed by Astrada that the SDK could not read. Kept for a person to look at. */
    public static final class KeptDelivery {
        public final String subaccountId;
        public final byte[] body;
        public final Map<String, String> headers;
        public final String reason;

        public KeptDelivery(String subaccountId, byte[] body, Map<String, String> headers, String reason) {
            this.subaccountId = subaccountId;
            this.body = body;
            this.headers = headers;
            this.reason = reason;
        }
    }

    // cookbook:end job-types
    // cookbook:start stores
    /** What the receiver needs from your app. Replace each with your database, cache or queue. */
    public interface ReceiverStores {
        /** The secret of the webhook you registered for this subaccount (recipe 2 saves it), or null. */
        String secretFor(String subaccountId);

        /** Whether this delivery id was recorded before (by {@code remember}). */
        boolean seen(String deliveryId);

        /**
         * Records a delivery id, after its event is on your queue. Keep ids for 2 days: Astrada stops
         * retrying a delivery a little over a day after the first attempt.
         */
        void remember(String deliveryId);

        /** Puts a verified event on your queue. */
        void enqueue(WebhookJob job);

        /** Keeps a signed delivery the SDK could not read. */
        void keep(KeptDelivery kept);
    }
    // cookbook:end stores

    /** The path each webhook is registered at: one per subaccount, so the path picks the secret. */
    public static final String DELIVERY_PREFIX = "/astrada/webhooks/";

    /**
     * The largest body read. Anyone can call this URL, and the body is held in memory until its
     * signature is checked, so stop at a cap (answered 413) instead of holding whatever is sent.
     */
    public static final int MAX_BODY_BYTES = 1024 * 1024;

    // cookbook:start receive
    /**
     * Checks one delivery and returns the status to answer with. Throws when the delivery should be
     * sent again (your store or queue failed): answer 500 then.
     */
    public static int receiveDelivery(ReceiverStores stores, String subaccountId, byte[] body, Map<String, String> headers) {
        String secret = stores.secretFor(subaccountId);
        if (secret == null) {
            // Not a webhook you registered (or its secret is missing from your store). Any answer
            // outside 2xx makes Astrada send a real delivery again later, after you fix the store.
            return 404;
        }

        WebhookEvent event;
        try {
            // The signature is checked on the raw bytes, before anything parses them.
            event = new WebhookVerifier(secret).verifyAndParse(body, headers);
            // Read the body now, so one this SDK cannot read is kept here, not lost in the worker.
            event.getData();
            event.getTransaction();
        } catch (WebhookVerifier.WebhookEventTypeMismatchException | WebhookEvent.WebhookPayloadException e) {
            // Signed by Astrada, but its body does not fit its type, or is not JSON. A retry would send
            // the same bytes, so keep it and answer 2xx. After the 2xx Astrada will not send it again:
            // if keeping it fails, this throws and the delivery gets a 500 instead.
            stores.keep(new KeptDelivery(subaccountId, body, headers, e.getMessage()));
            return 204;
        } catch (WebhookVerifier.WebhookVerificationException e) {
            // Cannot be trusted: a bad or missing signature, or a timestamp outside five minutes.
            return 400;
        }

        // A delivery that is retried keeps its id. Skip one you have already queued.
        if (stores.seen(event.getId())) {
            return 204;
        }
        // Queue first, then record the id. A crash between the two queues the retry again: an
        // occasional duplicate job, which the worker handles (each write is safe to repeat). The other
        // order would lose the event: the retry would find the id recorded and be skipped. To have no
        // duplicates at all, record the id and the job in one database transaction (an outbox).
        // If either step throws, the delivery gets a 500 and Astrada sends it again.
        stores.enqueue(new WebhookJob(subaccountId, event));
        stores.remember(event.getId());
        // Answer now. The work happens in the worker, after this answer.
        return 204;
    }
    // cookbook:end receive

    /** The request handler for your HTTP server. Every delivery gets an answer. */
    public static HttpHandler webhookEndpoint(ReceiverStores stores) {
        return exchange -> {
            String path = exchange.getRequestURI().getPath();
            String subaccountId = path.startsWith(DELIVERY_PREFIX) ? path.substring(DELIVERY_PREFIX.length()) : "";
            int status;
            if (!"POST".equals(exchange.getRequestMethod()) || subaccountId.isEmpty() || subaccountId.contains("/")) {
                status = 404;
            } else {
                try (InputStream in = exchange.getRequestBody()) {
                    byte[] body = in.readNBytes(MAX_BODY_BYTES + 1);
                    if (body.length > MAX_BODY_BYTES) {
                        in.transferTo(OutputStream.nullOutputStream()); // the rest is read and dropped, never held
                        status = 413;
                    } else {
                        status = receiveDelivery(stores, subaccountId, body, headersOf(exchange));
                    }
                } catch (RuntimeException | IOException e) {
                    // Your store or queue failed, or the client went away mid-body: 500, so Astrada
                    // sends it again.
                    System.err.println("webhook delivery not taken: " + e.getClass().getSimpleName());
                    status = 500;
                }
            }
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        };
    }

    /** The request headers with lower-case names, one value each. */
    static Map<String, String> headersOf(HttpExchange exchange) {
        Map<String, String> headers = new HashMap<>();
        for (Map.Entry<String, List<String>> header : exchange.getRequestHeaders().entrySet()) {
            if (!header.getValue().isEmpty()) {
                headers.put(header.getKey().toLowerCase(Locale.ROOT), header.getValue().get(0));
            }
        }
        return headers;
    }

    // cookbook:start transaction-table
    /** The newest copy of one transaction your app has seen. */
    public static final class TransactionRow {
        public final String status;
        public final BigDecimal amount;
        public final String currency;
        public final OffsetDateTime updatedAt;

        TransactionRow(String status, BigDecimal amount, String currency, OffsetDateTime updatedAt) {
            this.status = status;
            this.amount = amount;
            this.currency = currency;
            this.updatedAt = updatedAt;
        }
    }

    // cookbook:end transaction-table
    // cookbook:start worker
    /**
     * The worker: does the work for one event, after the delivery was answered. Events can arrive
     * in any order, and an event can be queued again after a crash, so each write here is safe to
     * repeat.
     */
    public static void work(WebhookJob job, Map<String, TransactionRow> transactions) {
        WebhookEvent event = job.event;
        String type = event.getType();
        if ("transaction.created".equals(type) || "transaction.updated".equals(type)) {
            Transaction transaction = event.getTransaction();
            String id = transaction.getId().toString();
            TransactionRow known = transactions.get(id);
            // Keep the newest copy: an older update that arrives late must not overwrite a newer one.
            if (known != null && !transaction.getUpdatedAt().isAfter(known.updatedAt)) {
                return;
            }
            transactions.put(id, new TransactionRow(transaction.getStatusRawValue(), transaction.getTransactionHoldAmount(),
                    transaction.getTransactionCurrency(), transaction.getUpdatedAt()));
            return;
        }
        if ("cardsubscription.created".equals(type)) {
            System.out.println("card enrolled on subaccount " + job.subaccountId + ": " + event.getCardSubscription().getCardId());
            return;
        }
        // Every other type, including types newer than this SDK: log it, or route it to its own worker.
        System.out.println("event " + type + " " + event.getId());
    }
    // cookbook:end worker

    /** In-memory stores for the demo. In production, each is your database or queue. */
    static final class DemoStores implements ReceiverStores {
        private final Set<String> seen = ConcurrentHashMap.newKeySet();
        private final Map<String, TransactionRow> transactions = new ConcurrentHashMap<>();
        private final ExecutorService worker = Executors.newSingleThreadExecutor();

        // Reads the file on every delivery to keep the demo short. Your app keeps the secrets in its
        // database or a cache, not a file read per request.
        @Override
        public String secretFor(String subaccountId) {
            try {
                JsonObject saved = JsonParser.parseString(
                        new String(Files.readAllBytes(Paths.get(".astrada-webhooks.json")), StandardCharsets.UTF_8))
                        .getAsJsonObject();
                JsonElement entry = saved.get(subaccountId);
                return entry == null ? null : entry.getAsJsonObject().get("secret").getAsString();
            } catch (NoSuchFileException e) {
                return null;
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }

        @Override
        public boolean seen(String deliveryId) {
            return seen.contains(deliveryId);
        }

        @Override
        public void remember(String deliveryId) {
            seen.add(deliveryId);
        }

        @Override
        public void enqueue(WebhookJob job) {
            // A real queue runs the worker in another process. Here it runs after the answer is sent.
            worker.submit(() -> work(job, transactions));
        }

        @Override
        public void keep(KeptDelivery kept) {
            System.err.println("kept a delivery the SDK could not read: " + kept.reason);
        }
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "3000"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", webhookEndpoint(new DemoStores()));
        server.start();
        System.out.println("Listening on http://localhost:" + port + DELIVERY_PREFIX + "<subaccountId>");
    }
}
