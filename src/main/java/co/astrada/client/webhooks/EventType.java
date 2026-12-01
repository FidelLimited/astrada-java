package co.astrada.client.webhooks;

import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.Cardholder;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMessage;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * A webhook event type and the class its body reads as. Hand-written; not generated. Use the
 * constants with {@link WebhookHandler#on}; the listener then receives the body already typed.
 * Events the API definition gives no model for read as {@code JsonObject}.
 *
 * @param <T> the class of the event's body
 */
public final class EventType<T> {
    public static final EventType<TransactionMessage> TRANSACTION_MESSAGE_CREATED =
            new EventType<>("transactionmessage.created", TransactionMessage.class, selfPath(".*/transaction-messages/[^/]+/?"));
    public static final EventType<Transaction> TRANSACTION_CREATED = new EventType<>("transaction.created", Transaction.class, selfPath(".*/transactions/[^/]+/?"));
    public static final EventType<Transaction> TRANSACTION_UPDATED = new EventType<>("transaction.updated", Transaction.class, selfPath(".*/transactions/[^/]+/?"));
    public static final EventType<CardSubscription> CARD_SUBSCRIPTION_CREATED =
            new EventType<>("cardsubscription.created", CardSubscription.class, selfPath(".*/card-subscriptions/[^/]+/?"));
    public static final EventType<CardSubscription> CARD_SUBSCRIPTION_UPDATED =
            new EventType<>("cardsubscription.updated", CardSubscription.class, selfPath(".*/card-subscriptions/[^/]+/?"));
    public static final EventType<Cardholder> CARDHOLDER_UPDATED = new EventType<>("cardholder.updated", Cardholder.class, selfPath(".*/cards/[^/]+/cardholder/?"));
    public static final EventType<JsonObject> BANK_LINK_COMPLETED = new EventType<>("banklink.completed", JsonObject.class, has("bankLinkId", "bankAccounts"));
    public static final EventType<JsonObject> BANK_ACCOUNT_STATE_CHANGED =
            new EventType<>("bankaccount.state_changed", JsonObject.class, has("bankAccountId", "state", "previousState"));
    public static final EventType<JsonObject> BANK_TRANSACTION_CREATED =
            new EventType<>("banktransaction.created", JsonObject.class,
                    has("id", "bankAccountId", "amount").and(b -> !b.has("deletedAt") || b.get("deletedAt").isJsonNull()));
    public static final EventType<JsonObject> BANK_TRANSACTION_DELETED =
            new EventType<>("banktransaction.deleted", JsonObject.class, has("id", "deletedAt"));
    public static final EventType<JsonObject> TRANSACTION_MATCH_CREATED =
            new EventType<>("transaction.match.created", JsonObject.class,
                    has("matchId", "matches").and(b -> !b.has("reason")));
    public static final EventType<JsonObject> TRANSACTION_MATCH_DELETED =
            new EventType<>("transaction.match.deleted", JsonObject.class, has("matchId", "bankTransactionId"));
    public static final EventType<JsonObject> NETWORK_BULK_FEED_STATE_CHANGED =
            new EventType<>("networkbulkfeed.statechanged", JsonObject.class, b -> selfPath(".*/network-bulk-feeds/[^/]+/?").test(b) && b.has("newState"));
    public static final EventType<JsonObject> ENRICHMENT_MERCHANT_CREATED =
            new EventType<>("enrichment.merchant.created", JsonObject.class, has("merchant"));

    private static final List<EventType<?>> ALL = Collections.unmodifiableList(Arrays.<EventType<?>>asList(
            TRANSACTION_MESSAGE_CREATED, TRANSACTION_CREATED, TRANSACTION_UPDATED, CARD_SUBSCRIPTION_CREATED,
            CARD_SUBSCRIPTION_UPDATED, CARDHOLDER_UPDATED, BANK_LINK_COMPLETED, BANK_ACCOUNT_STATE_CHANGED,
            BANK_TRANSACTION_CREATED, BANK_TRANSACTION_DELETED, TRANSACTION_MATCH_CREATED,
            TRANSACTION_MATCH_DELETED, NETWORK_BULK_FEED_STATE_CHANGED, ENRICHMENT_MERCHANT_CREATED));

    private final String name;
    private final Class<T> dataType;
    private final Predicate<JsonObject> shape;

    private EventType(String name, Class<T> dataType, Predicate<JsonObject> shape) {
        this.name = name;
        this.dataType = dataType;
        this.shape = shape;
    }

    private static Predicate<JsonObject> has(String... keys) {
        return body -> {
            for (String key : keys) {
                if (!body.has(key)) {
                    return false;
                }
            }
            return true;
        };
    }

    private static String selfHref(JsonObject body) {
        com.google.gson.JsonElement links = body.get("_links");
        com.google.gson.JsonElement self = links != null && links.isJsonObject() ? links.getAsJsonObject().get("self") : null;
        if (self != null && self.isJsonPrimitive()) {
            return self.getAsString(); // a bare link, as some answers send it
        }
        com.google.gson.JsonElement href = self != null && self.isJsonObject() ? self.getAsJsonObject().get("href") : null;
        return href != null && href.isJsonPrimitive() ? href.getAsString() : null;
    }

    /**
     * The self link's path matches {@code pathPattern}. Only the path part is compared, so an
     * absolute href ({@code https://api.astrada.co/transactions/...}) or a prefixed one
     * ({@code /v1/transactions/...}) fits as well as a relative one.
     */
    private static Predicate<JsonObject> selfPath(String pathPattern) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(pathPattern);
        return body -> {
            String href = selfHref(body);
            if (href == null) {
                return false;
            }
            String path;
            try {
                path = java.net.URI.create(href.trim()).getPath();
            } catch (IllegalArgumentException e) {
                path = href;
            }
            return path != null && pattern.matcher(path).matches();
        };
    }

    /**
     * Whether {@code body} has this event type's shape: the resource its self link names, or the
     * fields that tell it from the other events. Only positive checks, so a field the API adds never
     * makes a body fail, with two exceptions that keep a deleted delivery from passing as its
     * created sibling even when it still carries the created fields: banktransaction.created refuses
     * a body with a non-null {@code deletedAt}, and transaction.match.created refuses a body with a
     * top-level {@code reason} (a created match has {@code reasons}). A type newer than this SDK fits
     * any body. Used only when the body has
     * no {@code eventType} of its own (see {@link WebhookVerifier#verifyAndParse}). The {@code webhook-event-type} header is not
     * signed, so {@link WebhookVerifier#verifyAndParse} refuses a body that does not fit the type
     * the header names. A {@code .created} and an {@code .updated} of one resource have the same
     * shape and cannot be told apart this way. An event type this SDK does not know fits any body.
     */
    public boolean fits(JsonObject body) {
        return shape == null || shape.test(body);
    }

    /** Every event type this SDK knows. */
    public static List<EventType<?>> values() {
        return ALL;
    }

    /**
     * The event type with this name ({@code webhook-event-type}); for a name this SDK does not know,
     * a type whose body reads as {@code JsonObject}.
     */
    public static EventType<?> of(String name) {
        Objects.requireNonNull(name, "name");
        for (EventType<?> t : ALL) {
            if (t.name.equals(name)) {
                return t;
            }
        }
        return new EventType<>(name, JsonObject.class, null);
    }

    /** The name the API sends, for example {@code transaction.created}. */
    public String getName() {
        return name;
    }

    /** The class the body reads as. */
    public Class<T> getDataType() {
        return dataType;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof EventType && ((EventType<?>) o).name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
