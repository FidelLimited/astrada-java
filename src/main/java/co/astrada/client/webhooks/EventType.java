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
    // Each rule asks only for what the producer always sets. The producers are service-banking
    // (apps/banking-api/src/common/services/webhook.service.ts, "banking" below),
    // service-transactions-platform, service-card-subscription, service-network-bulk-feed and
    // service-enrichments. The file:line notes were read on 2026-12-01 at the commits named, and line
    // numbers drift: they point to where to look, not to current lines.
    // A key whose value is null counts as present, except where the producer never sends null
    // (transactionmessage.created's id and messageType). The same rules in all three SDKs.

    // service-transactions-platform a7cb172a src/domain/entities/transaction-message-webhook.ts:4-51:
    // id (25) and messageType (35) are never null; cardId (20) is always a key, null for card-less
    // bank-sourced messages. No _links in the payload (and none in real deliveries).
    public static final EventType<TransactionMessage> TRANSACTION_MESSAGE_CREATED =
            new EventType<>("transactionmessage.created", TransactionMessage.class, transactionMessage());
    // service-transactions-platform a7cb172a src/data-mappers/transaction.ts:95: self /transactions/{id}.
    public static final EventType<Transaction> TRANSACTION_CREATED = new EventType<>("transaction.created", Transaction.class, selfPath("transactions/{id}"));
    public static final EventType<Transaction> TRANSACTION_UPDATED = new EventType<>("transaction.updated", Transaction.class, selfPath("transactions/{id}"));
    // service-card-subscription ee75f297 src/core/models/cards-subscription-service/
    // card-subscription-resource.mts:27,67,80: self /card-subscriptions/{id}.
    public static final EventType<CardSubscription> CARD_SUBSCRIPTION_CREATED =
            new EventType<>("cardsubscription.created", CardSubscription.class, selfPath("card-subscriptions/{id}"));
    public static final EventType<CardSubscription> CARD_SUBSCRIPTION_UPDATED =
            new EventType<>("cardsubscription.updated", CardSubscription.class, selfPath("card-subscriptions/{id}"));
    // service-card-subscription ee75f297 src/core/models/cards-service/card-resource.mts:54:
    // self /cards/{cardId}/cardholder.
    public static final EventType<Cardholder> CARDHOLDER_UPDATED = new EventType<>("cardholder.updated", Cardholder.class, selfPath("cards/{id}/cardholder"));
    // banking emitBankLinkCompleted, payload at 527-532: bankLinkId and bankAccounts always.
    public static final EventType<JsonObject> BANK_LINK_COMPLETED = new EventType<>("banklink.completed", JsonObject.class, has("bankLinkId", "bankAccounts"));
    // banking emitBankAccountStateChanged, payload at 601-606: bankAccountId, state, previousState.
    public static final EventType<JsonObject> BANK_ACCOUNT_STATE_CHANGED =
            new EventType<>("bankaccount.state_changed", JsonObject.class, has("bankAccountId", "state", "previousState"));
    // banking emitBankTransactionCreated, payload at 189-217: id and amount always; bankAccountId
    // (191-192) is dropped when neither source has it, so it is not required. deletedAt never.
    public static final EventType<JsonObject> BANK_TRANSACTION_CREATED =
            new EventType<>("banktransaction.created", JsonObject.class,
                    has("id", "amount").and(b -> !b.has("deletedAt") || b.get("deletedAt").isJsonNull()));
    // banking emitBankTransactionDeleted, payload at 278-284: id and deletedAt (282) always;
    // bankAccountId (280-281) can be left out, so it is not required.
    public static final EventType<JsonObject> BANK_TRANSACTION_DELETED =
            new EventType<>("banktransaction.deleted", JsonObject.class, has("id", "deletedAt"));
    // banking emitTransactionMatchCreated, payload at 424-450: matchId (427) and matches (440) always,
    // and matches is never on a deletion. A created match has "reasons" (439) and no top-level
    // "reason" key at all; emitTransactionMatchDeleted always sets "reason" (351) to a non-null
    // string (its parameter, 331). So only a non-null reason marks a deletion, and a null one counts
    // as absent, as a null deletedAt does on banktransaction.created (service-banking 9246d134).
    public static final EventType<JsonObject> TRANSACTION_MATCH_CREATED =
            new EventType<>("transaction.match.created", JsonObject.class,
                    has("matchId", "matches").and(b -> !b.has("reason") || b.get("reason").isJsonNull()));
    // banking emitTransactionMatchDeleted, payload at 347-352: matchId, bankTransactionId and reason
    // (a required argument: bank_transaction_retired or rematch_superseded) always.
    public static final EventType<JsonObject> TRANSACTION_MATCH_DELETED =
            new EventType<>("transaction.match.deleted", JsonObject.class, has("matchId", "bankTransactionId", "reason"));
    // service-network-bulk-feed 8f40e66 src/services/network-bulk-feed-webhook-emission-service.ts:
    // _links.self /network-bulk-feeds/{id} (41-45) and newState (50) always.
    public static final EventType<JsonObject> NETWORK_BULK_FEED_STATE_CHANGED =
            new EventType<>("networkbulkfeed.statechanged", JsonObject.class, b -> selfPath("network-bulk-feeds/{id}").test(b) && b.has("newState"));
    // service-enrichments 428a3e3 src/services/enrich-transaction-message-service.ts:262: merchant always.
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

    /**
     * transactionmessage.created: a body with {@code id} and {@code messageType} set (not null) and a
     * {@code cardId} key (its value may be null), the same rule in all three SDKs. Real
     * deliveries carry no {@code _links} (seen in the sandbox, 2026-12-01), so the self link cannot be
     * required; when one is there it must still name a transaction message. No other event's body has
     * {@code messageType}.
     */
    private static Predicate<JsonObject> transactionMessage() {
        Predicate<JsonObject> self = selfPath("transaction-messages/{id}");
        return has("cardId").and(b -> present(b, "id") && present(b, "messageType"))
                .and(b -> selfHref(b) == null || self.test(b));
    }

    /** {@code body} has {@code key} with a value other than null. */
    private static boolean present(JsonObject body, String key) {
        return body.has(key) && !body.get(key).isJsonNull();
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
     * The self link's path ends with the segments of {@code template}, such as
     * {@code "transactions/{id}"}: a literal segment is compared as it is, and a {@code {name}}
     * segment stands for any one non-empty segment. One trailing "/" is allowed, and a "/" must come
     * before the first segment. Only the path part is compared, so an absolute href
     * ({@code https://api.astrada.co/transactions/...}) or a prefixed one ({@code /v1/transactions/...})
     * fits as well as a relative one.
     */
    private static Predicate<JsonObject> selfPath(String template) {
        List<String> expected = segments(template);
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
            return path != null && endsWithSegments(path, expected);
        };
    }

    /** Whether {@code path} (one trailing "/" allowed) ends with "/" and then the template's segments. */
    static boolean endsWithSegments(String path, List<String> template) {
        String trimmed = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        List<String> actual = segments(trimmed);
        // One more segment than the template: the text before the "/" that leads the template.
        int offset = actual.size() - template.size();
        if (offset < 1) {
            return false;
        }
        for (int i = 0; i < template.size(); i++) {
            String want = template.get(i);
            String got = actual.get(offset + i);
            boolean parameter = want.startsWith("{") && want.endsWith("}");
            if (parameter ? got.isEmpty() : !want.equals(got)) {
                return false;
            }
        }
        return true;
    }

    /** {@code path} cut at every "/", empty segments kept ("/a//b/" is "", "a", "", "b", ""). */
    static List<String> segments(String path) {
        List<String> out = new java.util.ArrayList<>();
        int start = 0;
        for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', start)) {
            out.add(path.substring(start, slash));
            start = slash + 1;
        }
        out.add(path.substring(start));
        return out;
    }

    /**
     * Whether {@code body} has this event type's shape: the resource its self link names, or the
     * fields that tell it from the other events. Only positive checks, so a field the API adds never
     * makes a body fail, with two exceptions that keep a deleted delivery from passing as its
     * created sibling even when it still carries the created fields: banktransaction.created refuses
     * a body with a non-null {@code deletedAt}, and transaction.match.created refuses a body with a
     * non-null top-level {@code reason} (a created match has {@code reasons}). These two rules must
     * change if the API adds {@code deletedAt} or {@code reason} to created bodies;
     * EventTypeSiblingsTest fails if a documented created sample gains either. A type newer than
     * this SDK fits any body. Used only when the body has no {@code eventType} of its own (see
     * {@link WebhookVerifier#verifyAndParse}). The {@code webhook-event-type} header is not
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
