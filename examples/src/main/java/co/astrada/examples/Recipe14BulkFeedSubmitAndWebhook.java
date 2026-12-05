/*
 * Recipe 14: submit a network bulk feed, hear when its state changes, and read its results.
 *
 * With bulk enrollment the card network sends Astrada a company's cards on a schedule. You
 * register the company's program as a network bulk feed on a subaccount; the feed starts
 * `submitted`, and Astrada sends `networkbulkfeed.statechanged` when it moves on: `active` once
 * cards arrive, `failed` (Visa only) with an `errorReason`, or later `deactivated`. This:
 * - submits the feed, and on a 409 (the feed exists already) finds the existing one and uses it,
 *   so submitting again is safe. The SDK sends an Idempotency-Key with the create and retries it
 *   under that key, so do not wrap it in a retry loop of your own. A 409 with code
 *   IDEMPOTENCY_KEY_IN_FLIGHT is not a duplicate feed: the first attempt may still be running, so
 *   it is thrown for you to try again later;
 * - handles `networkbulkfeed.statechanged` as a step of recipe 1's worker: recipe 1 receives,
 *   checks and queues the delivery, then this reads the feed again and its cards. Add
 *   `networkbulkfeed.statechanged` to the event types of recipe 2's webhook;
 * - reads the results: the feed's state now (the event says what changed; a later event may
 *   have moved it on) and its card subscriptions counted by state.
 *
 * In the sandbox, play the network with the bulk feed simulation: see "Sandbox simulation" and
 * the sandbox test recipes page. This recipe uses only calls that also work in production.
 *
 * Scopes: network-bulk-feeds:write (submit), network-bulk-feeds:read, card-subscriptions:read.
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe14BulkFeedSubmitAndWebhook
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), ASTRADA_SUBACCOUNT_ID, FEED_NETWORK (VISA,
 *          MASTERCARD or AMEX) and FEED_NETWORK_REFERENCE (the company's reference at that
 *          network: a Visa RPIC such as 1_123_45_6789, a Mastercard Delivery ID such as
 *          G1234567, an Amex Recipient ID such as R123456).
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.ConflictException;
import co.astrada.client.Environment;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.NetworkBulkFeedCreateAmex;
import co.astrada.client.model.NetworkBulkFeedCreateMastercard;
import co.astrada.client.model.NetworkBulkFeedCreateVisa;
import co.astrada.client.model.NetworkBulkFeeds;
import co.astrada.client.resources.ListCardSubscriptionsRequest;
import co.astrada.client.resources.ListNetworkBulkFeedsRequest;
import co.astrada.client.webhooks.WebhookEvent;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class Recipe14BulkFeedSubmitAndWebhook {
    private Recipe14BulkFeedSubmitAndWebhook() {}

    // cookbook:start submit
    /** The feed, and whether this call created it. */
    public static final class Submitted {
        public final NetworkBulkFeeds feed;
        public final boolean created;

        Submitted(NetworkBulkFeeds feed, boolean created) {
            this.feed = feed;
            this.created = created;
        }
    }

    /**
     * Creates the feed, or finds the one that exists already (409). {@code type} is the rail
     * (VCF or VBDS for Visa; null lets Astrada find it), and is left out for the other networks.
     */
    public static Submitted submitBulkFeed(ApiClient client, String network, String type, String networkReference,
            UUID subaccountId) {
        try {
            NetworkBulkFeeds feed;
            switch (network) {
                case "VISA":
                    feed = client.networkBulkFeeds().create(new NetworkBulkFeedCreateVisa()
                            .network(NetworkBulkFeedCreateVisa.NetworkEnum.VISA)
                            .type(type == null ? null : NetworkBulkFeedCreateVisa.TypeEnum.fromValue(type))
                            .networkReference(networkReference).subaccountId(subaccountId));
                    break;
                case "MASTERCARD":
                    feed = client.networkBulkFeeds().create(new NetworkBulkFeedCreateMastercard()
                            .network(NetworkBulkFeedCreateMastercard.NetworkEnum.MASTERCARD)
                            .networkReference(networkReference).subaccountId(subaccountId));
                    break;
                case "AMEX":
                    feed = client.networkBulkFeeds().create(new NetworkBulkFeedCreateAmex()
                            .network(NetworkBulkFeedCreateAmex.NetworkEnum.AMEX)
                            .networkReference(networkReference).subaccountId(subaccountId));
                    break;
                default:
                    throw new IllegalArgumentException("network must be VISA, MASTERCARD or AMEX");
            }
            return new Submitted(feed, true);
        } catch (ConflictException e) {
            if ("IDEMPOTENCY_KEY_IN_FLIGHT".equals(e.getCode())) {
                throw e; // still running after the SDK's retries: not a duplicate feed. Try again later.
            }
            // 409: a feed for this network reference exists. Use it when it is on this subaccount.
            for (NetworkBulkFeeds feed : client.networkBulkFeeds().listAll(ListNetworkBulkFeedsRequest.builder()
                    .networkReference(networkReference).subaccountId(subaccountId).build())) {
                if (network.equals(feed.getNetworkRawValue())) {
                    return new Submitted(feed, false);
                }
            }
            throw e; // it exists, but not on this subaccount: a person needs to look
        }
    }
    // cookbook:end submit

    // cookbook:start feed-results
    /** What a feed has done so far. */
    public static final class FeedResults {
        public final UUID feedId;
        public final String state;
        public final String type;
        /** Why it failed, when {@code state} is {@code failed} (Visa only). */
        public final String errorReason;
        /** The card subscriptions the feed made, counted by their state. */
        public final Map<String, Integer> subscriptionsByState;

        FeedResults(UUID feedId, String state, String type, String errorReason, Map<String, Integer> subscriptionsByState) {
            this.feedId = feedId;
            this.state = state;
            this.type = type;
            this.errorReason = errorReason;
            this.subscriptionsByState = subscriptionsByState;
        }

        @Override
        public String toString() {
            return feedId + " " + state + " " + type + " " + errorReason + " " + subscriptionsByState;
        }
    }

    // cookbook:end feed-results
    // cookbook:start results
    /** Reads the feed as it is now, and counts its card subscriptions by state. */
    public static FeedResults readFeedResults(ApiClient client, UUID feedId) {
        NetworkBulkFeeds feed = client.networkBulkFeeds().get(feedId);
        Map<String, Integer> byState = new TreeMap<>();
        for (CardSubscription subscription : client.cardSubscriptions().listAll(ListCardSubscriptionsRequest.builder()
                .networkBulkFeedId(feedId).limit(100).build())) {
            byState.merge(subscription.getStateRawValue(), 1, Integer::sum);
        }
        return new FeedResults(feed.getId(), feed.getStateRawValue(), feed.getTypeRawValue(), feed.getErrorReason(), byState);
    }
    // cookbook:end results

    // cookbook:start on-event
    /**
     * The worker step for {@code networkbulkfeed.statechanged}: call it from recipe 1's {@code work}
     * with its job's event. Returns the feed's results, or null for another event type. Safe to repeat.
     */
    public static FeedResults onBulkFeedEvent(ApiClient client, WebhookEvent event, BiConsumer<FeedResults, Map<String, String>> report) {
        if (!"networkbulkfeed.statechanged".equals(event.getType())) {
            return null;
        }
        JsonObject data = event.getData();
        JsonElement id = data.get("id");
        if (id == null || !id.isJsonPrimitive()) {
            return null;
        }
        FeedResults results = readFeedResults(client, UUID.fromString(id.getAsString()));
        Map<String, String> change = new TreeMap<>();
        for (String key : List.of("oldState", "newState")) {
            JsonElement state = data.get(key);
            // Missing or JSON null reads as "null" rather than throwing in the worker.
            change.put(key, state == null || state.isJsonNull() ? "null" : state.getAsString());
        }
        report.accept(results, change);
        return results;
    }
    // cookbook:end on-event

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
        ApiClient client = clientFromEnv();
        Submitted submitted = submitBulkFeed(client, requireEnv("FEED_NETWORK"), null, requireEnv("FEED_NETWORK_REFERENCE"),
                UUID.fromString(requireEnv("ASTRADA_SUBACCOUNT_ID")));
        System.out.println((submitted.created ? "submitted " : "already there ") + submitted.feed.getId() + " "
                + submitted.feed.getStateRawValue());
        // The state changes later; recipe 1 receives the event and onBulkFeedEvent reads the results.
        System.out.println(readFeedResults(client, submitted.feed.getId()));
    }
}
