/*
 * Recipe 2: register one webhook per subaccount, before anything happens on it.
 *
 * Each subaccount gets its own webhook, at a URL with the subaccount id in its path, so your
 * receiver (recipe 1) knows which secret to check a delivery with. Astrada returns a webhook's
 * secret only once, when the webhook is created, so this saves it at once. Run it right after you
 * create a subaccount (recipe 3), before any card is enrolled on it: an event that happens while
 * a subaccount has no webhook is not delivered later.
 *
 * Running it again is safe. It keeps the webhook whose secret you hold, updates its event types
 * if they changed, makes a new one if you hold no secret (say a crash came between the create
 * and the save), and deletes any other webhook at the same URL, since your receiver would refuse
 * that webhook's deliveries. Webhooks of the subaccount at other URLs are left alone.
 *
 * Scopes: webhooks:read, webhooks:write.
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe02RegisterWebhookPerSubaccount
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), ASTRADA_SUBACCOUNT_ID, and
 *          WEBHOOK_BASE_URL (your receiver's public https address, such as
 *          https://hooks.northwind.example).
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Webhook;
import co.astrada.client.model.WebhookCreateParams;
import co.astrada.client.model.WebhookCreateResult;
import co.astrada.client.model.WebhookUpdateParams;
import co.astrada.client.resources.ListWebhooksRequest;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public final class Recipe02RegisterWebhookPerSubaccount {
    private Recipe02RegisterWebhookPerSubaccount() {}

    // cookbook:start registrations
    /** The events this app wants. Add the ones you handle; the worker in recipe 1 logs the rest. */
    public static final List<String> EVENT_TYPES = Collections.unmodifiableList(Arrays.asList(
            "cardsubscription.created",
            "cardsubscription.updated",
            "transaction.created",
            "transaction.updated"));

    /** A subaccount's webhook id and secret. */
    public static final class Registration {
        public final UUID webhookId;
        public final String secret;

        public Registration(UUID webhookId, String secret) {
            this.webhookId = webhookId;
            this.secret = secret;
        }
    }

    /** Where you keep each subaccount's webhook id and secret (a table in your database). */
    public interface WebhookRegistrations {
        Registration get(UUID subaccountId);

        void save(UUID subaccountId, Registration registration);
    }

    /** The URL of a subaccount's webhook: recipe 1 reads the subaccount id back from the path. */
    public static String webhookUrlFor(String receiverBaseUrl, UUID subaccountId) {
        String base = receiverBaseUrl;
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/astrada/webhooks/"
                + URLEncoder.encode(subaccountId.toString(), StandardCharsets.UTF_8);
    }

    /** What ensureWebhook did. */
    public static final class EnsureWebhookResult {
        public UUID webhookId;
        public boolean created;
        public boolean updated;
        public final List<UUID> deleted = new ArrayList<>();
    }

    // cookbook:end registrations
    // cookbook:start ensure-webhook
    /** Makes sure the subaccount has exactly one webhook at your URL, and that you hold its secret. */
    public static EnsureWebhookResult ensureWebhook(ApiClient client, WebhookRegistrations registrations, UUID subaccountId,
            String receiverBaseUrl, List<String> eventTypes) {
        String url = webhookUrlFor(receiverBaseUrl, subaccountId);
        Registration saved = registrations.get(subaccountId);

        // Every webhook of this subaccount at your URL, across all pages.
        List<Webhook> atOurUrl = new ArrayList<>();
        for (Webhook webhook : client.webhooks().listAll(ListWebhooksRequest.builder().subaccountId(subaccountId).build())) {
            if (url.equals(String.valueOf(webhook.getUrl()))) {
                atOurUrl.add(webhook);
            }
        }

        EnsureWebhookResult result = new EnsureWebhookResult();
        Webhook kept = null;
        for (Webhook webhook : atOurUrl) {
            if (saved != null && webhook.getId().equals(saved.webhookId)) {
                kept = webhook;
            }
        }
        if (kept == null) {
            // No webhook whose secret you hold: make one, and save its secret before anything else.
            // The SDK retries this create under one Idempotency-Key, so a lost answer does not make two.
            WebhookCreateResult created = client.webhooks().create(new WebhookCreateParams()
                    .url(URI.create(url))
                    .subaccountId(subaccountId)
                    .eventTypes(eventTypes.stream().map(WebhookCreateParams.EventTypesEnum::fromValue).collect(Collectors.toList()))
                    .enabled(true)
                    .description("Northwind Travel receiver"));
            registrations.save(subaccountId, new Registration(created.getId(), created.getSecret()));
            result.webhookId = created.getId();
            result.created = true;
        } else {
            result.webhookId = kept.getId();
            // The raw values keep event types newer than this SDK as sent, so they compare too.
            List<String> raw = kept.getEventTypesRawValues();
            List<String> current = (raw == null ? List.<String>of() : raw).stream().sorted().collect(Collectors.toList());
            if (!current.equals(eventTypes.stream().sorted().collect(Collectors.toList()))) {
                client.webhooks().update(kept.getId(), new WebhookUpdateParams()
                        .eventTypes(eventTypes.stream().map(WebhookUpdateParams.EventTypesEnum::fromValue).collect(Collectors.toList())));
                result.updated = true;
            }
        }

        // Any other webhook at your URL signs with a secret you do not hold, so recipe 1 would answer
        // its deliveries with 400. Delete it, after the one you keep exists.
        for (Webhook webhook : atOurUrl) {
            if (!webhook.getId().equals(result.webhookId)) {
                client.webhooks().delete(webhook.getId());
                result.deleted.add(webhook.getId());
            }
        }
        return result;
    }
    // cookbook:end ensure-webhook

    /** The demo's store: a local file that only you can read (recipe 1's demo reads it too). */
    public static final String DEMO_REGISTRATIONS_FILE = ".astrada-webhooks.json";

    /**
     * A file for the demo, so a second run finds the webhook it made. It holds secrets: keep it out
     * of git. Your app keeps these in its database, next to the subaccount.
     */
    static final class DemoRegistrations implements WebhookRegistrations {
        private final Path file = Paths.get(DEMO_REGISTRATIONS_FILE);

        private JsonObject read() {
            try {
                return JsonParser.parseString(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (NoSuchFileException e) {
                return new JsonObject();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }

        @Override
        public Registration get(UUID subaccountId) {
            JsonObject entry = read().getAsJsonObject(subaccountId.toString());
            return entry == null ? null
                    : new Registration(UUID.fromString(entry.get("webhookId").getAsString()), entry.get("secret").getAsString());
        }

        @Override
        public void save(UUID subaccountId, Registration registration) {
            JsonObject all = read();
            JsonObject entry = new JsonObject();
            entry.addProperty("webhookId", registration.webhookId.toString());
            entry.addProperty("secret", registration.secret);
            all.add(subaccountId.toString(), entry);
            try {
                if (!Files.exists(file)) {
                    try {
                        // Only you may read the secrets file.
                        Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
                    } catch (UnsupportedOperationException notPosix) {
                        // Windows has no POSIX permissions: the file gets the folder's default access.
                        Files.createFile(file);
                    }
                }
                Files.write(file, new Gson().toJson(all).getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
    }

    static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Set " + name);
        }
        return value;
    }

    static ApiClient clientFromEnv() {
        String environment = System.getenv().getOrDefault("ASTRADA_ENVIRONMENT", "sandbox");
        if (!environment.equals("sandbox") && !environment.equals("production")) {
            throw new IllegalStateException("ASTRADA_ENVIRONMENT must be sandbox or production");
        }
        return Astrada.builder()
                .environment(environment.equals("sandbox") ? Environment.SANDBOX : Environment.PRODUCTION)
                .credentials(requireEnv("ASTRADA_ACCOUNT_ID"), requireEnv("ASTRADA_CLIENT_ID"), requireEnv("ASTRADA_CLIENT_SECRET"))
                .build();
    }

    public static void main(String[] args) {
        EnsureWebhookResult result = ensureWebhook(clientFromEnv(), new DemoRegistrations(),
                UUID.fromString(requireEnv("ASTRADA_SUBACCOUNT_ID")), requireEnv("WEBHOOK_BASE_URL"), EVENT_TYPES);
        // Never the secret: it is a credential.
        System.out.println("webhook " + result.webhookId + " created " + result.created + " updated " + result.updated
                + " deleted " + result.deleted);
    }
}
