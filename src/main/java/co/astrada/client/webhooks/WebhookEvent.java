package co.astrada.client.webhooks;

import co.astrada.client.JSON;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.Cardholder;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.model.TransactionWebhookPayloadMessage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A verified webhook delivery: its event type and its body. Hand-written; not generated.
 * {@link WebhookVerifier#verifyAndParse} makes one.
 *
 * <p>The body is the resource itself, as the matching GET returns it. The typed getters read the
 * events whose body the API definition describes:
 * <ul>
 *   <li>{@code transaction.created}, {@code transaction.updated}: {@link #getTransaction()}, and
 *       {@link #getMessages()} (or the short form, {@link #getTransactionMessages()}) for the
 *       messages in its {@code _embedded.messages}</li>
 *   <li>{@code transactionmessage.created}: {@link #getTransactionMessage()}</li>
 *   <li>{@code cardsubscription.created}, {@code cardsubscription.updated}:
 *       {@link #getCardSubscription()}</li>
 *   <li>{@code cardholder.updated}: {@link #getCardholder()}</li>
 * </ul>
 * {@link #getData(EventType)} reads any event by its {@link EventType}, and {@link WebhookHandler}
 * calls a listener per event type. The bank, match, bulk feed and enrichment events read as their
 * models through their {@code _TYPED} constants, for example
 * {@code getData(EventType.BANK_LINK_COMPLETED_TYPED)}.
 *
 * <p>A body that does not fit its model throws {@link WebhookPayloadException}, whose
 * {@link WebhookPayloadException#getFieldPath()} names the field. A field the definition requires
 * but the body lacks (for example {@code transactionOccurrenceDate}) reads as null, so the event is
 * kept; {@link WebhookHandler#strict(boolean)} makes such a body throw, naming the field.
 * For any other event read {@link #getData()}, or {@link #getData(Class)} with a model.
 */
public final class WebhookEvent {
    public static final String TRANSACTION_CREATED = "transaction.created";
    public static final String TRANSACTION_UPDATED = "transaction.updated";
    public static final String TRANSACTION_MESSAGE_CREATED = "transactionmessage.created";
    public static final String CARD_SUBSCRIPTION_CREATED = "cardsubscription.created";
    public static final String CARD_SUBSCRIPTION_UPDATED = "cardsubscription.updated";
    public static final String CARDHOLDER_UPDATED = "cardholder.updated";

    private final String id;
    private final String type;
    private final String payload;
    private final Instant timestamp;
    private JsonObject data;

    /**
     * A delivery your server verified earlier and stored, read again: for replaying an event this SDK
     * could not read when it arrived ({@link WebhookPayloadException}), after you update the SDK. It
     * checks no signature (and {@link WebhookVerifier}'s age limit would refuse a stored delivery
     * anyway), so pass only what you stored after a successful check, never a body from a request,
     * and keep that record of the check with it. Skip ids you already handled; for a transaction
     * apply it only if its {@code updatedAt} is newer than your copy's, and for other resources
     * fetch the current state first ({@link #getId()} and the send time are no guide to order).
     *
     * @throws IllegalArgumentException an empty id, a blank type, or no body
     *
     * @param id the delivery's {@code webhook-id} ({@link #getId()})
     * @param type the delivery's {@code webhook-event-type} ({@link #getType()}); null when the
     *     delivery had none, as {@link WebhookVerifier#verifyAndParse} allows
     * @param payload the raw body as received ({@link #getPayload()})
     */
    public static WebhookEvent parseStored(String id, String type, String payload) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("parseStored needs the stored webhook-id (id is empty)");
        }
        if (type != null && type.trim().isEmpty()) {
            // Null is allowed, as verifyAndParse allows a delivery without the header.
            throw new IllegalArgumentException("parseStored needs the stored webhook-event-type, or null when the "
                    + "delivery had none (type is blank)");
        }
        if (payload == null) {
            throw new IllegalArgumentException("parseStored needs the stored body");
        }
        return new WebhookEvent(id, type, payload, null);
    }

    /**
     * Same as {@link #parseStored(String, String, String)}, with the delivery's stored
     * {@code webhook-timestamp} so {@link #getTimestamp()} has it.
     */
    public static WebhookEvent parseStored(String id, String type, String payload, Instant timestamp) {
        WebhookEvent event = parseStored(id, type, payload);
        return new WebhookEvent(event.id, event.type, event.payload, timestamp);
    }

    WebhookEvent(String id, String type, String payload, Instant timestamp) {
        this.id = id;
        this.type = type;
        this.payload = payload;
        this.timestamp = timestamp;
    }

    /**
     * When Astrada sent this delivery (its {@code webhook-timestamp} header, the time the signature
     * covers); a retry has a later time than the first attempt. Null for a stored delivery read
     * without one. It is not when the event happened: read that from the body.
     */
    public Instant getTimestamp() {
        return timestamp;
    }

    /** The delivery's {@code webhook-id}; the same on every retry of one event, so use it to skip duplicates. */
    public String getId() {
        return id;
    }

    /**
     * The event type, for example {@code transaction.created}: the signed body's top-level
     * {@code eventType} when it has one, otherwise the {@code webhook-event-type} header (which the
     * signature does not cover; {@link WebhookVerifier#verifyAndParse} then checks the body has
     * that type's shape). Null when neither is there.
     */
    public String getType() {
        return type;
    }

    /** The raw body, as received. */
    public String getPayload() {
        return payload;
    }

    /**
     * The body as a JSON object.
     *
     * @throws WebhookPayloadException the body is not a JSON object: store the delivery, answer 5xx,
     *     then 2xx once stored (see {@link #getData(Class)}), and replay it with {@link #parseStored}
     */
    public synchronized JsonObject getData() {
        if (data == null) {
            JsonElement element;
            try {
                element = JsonParser.parseString(payload);
            } catch (RuntimeException e) {
                throw new WebhookPayloadException("The webhook body (" + type + ") is not JSON: " + e.getMessage(), e);
            }
            if (!element.isJsonObject()) {
                throw new WebhookPayloadException("The webhook body (" + type + ") is not a JSON object", null);
            }
            data = element.getAsJsonObject();
        }
        return data;
    }

    /**
     * The body read as a generated model, for example {@code BankTransaction.class}.
     *
     * @throws WebhookPayloadException the body does not fit the model (often an SDK older than the
     *     event). Store the delivery first ({@link #getId()}, {@link #getType()},
     *     {@link #getPayload()} and the time of the check), then answer 5xx so Astrada delivers it
     *     again; answer 2xx once it is stored and has failed a few times. After updating the SDK,
     *     read the stored copy with {@link #parseStored}. Answer 400 only for a bad signature or timestamp.
     */
    @SuppressWarnings("unchecked")
    public <T> T getData(Class<T> type) {
        JsonObject json = getData();
        if (type == TransactionMessage.class && isType(TRANSACTION_MESSAGE_CREATED)
                && co.astrada.client.Strictness.isStrict() && !json.has("_links")) {
            // The same reading as getData(EventType.TRANSACTION_MESSAGE_CREATED), so a strict read of
            // a real delivery (no _links) works through every getter.
            return (T) transactionMessageWithoutLinks();
        }
        try {
            return JSON.getGson().fromJson(json, type);
        } catch (RuntimeException e) {
            throw new WebhookPayloadException("The webhook body (" + this.type + ") does not fit "
                    + type.getSimpleName() + ": " + e.getMessage(), e, fieldPath(e));
        }
    }

    /**
     * A delivery whose body this SDK cannot read as its model: one that passed the signature check,
     * or a stored one read with {@link #parseStored}. For a delivery just received, store it first
     * (id, type, raw body and the time of the check), then answer 5xx so Astrada delivers it again,
     * and answer 2xx once it is stored and has failed a few times. After updating the SDK, read the
     * stored copy with {@link #parseStored}. Answer 400 only for a bad signature or timestamp.
     */
    public static final class WebhookPayloadException extends RuntimeException {
        private final String fieldPath;
        private final boolean notJson;

        WebhookPayloadException(String message, Throwable cause) {
            this(message, cause, null);
        }

        WebhookPayloadException(String message, Throwable cause, String fieldPath) {
            this(message, cause, fieldPath, false);
        }

        private WebhookPayloadException(String message, Throwable cause, String fieldPath, boolean notJson) {
            super(message, cause);
            this.fieldPath = fieldPath;
            this.notJson = notJson;
        }

        /** For a signed body that is not JSON at all. */
        static WebhookPayloadException notJson(Throwable cause) {
            return new WebhookPayloadException("The signed webhook body is not JSON", cause, null, true);
        }

        /**
         * Whether the signed body is not JSON at all (strict JSON, one value, nothing after it). Such a
         * delivery came from Astrada and a retry cannot fix it: keep it and answer 2xx. Otherwise the
         * body is JSON this SDK cannot read for its type.
         */
        public boolean isNotJson() {
            return notJson;
        }

        /**
         * The path of the field that does not fit, from the top of the body (for example
         * {@code transactionOccurrenceDate} or {@code _embedded.card.id}); null when the body as a
         * whole is unreadable.
         */
        public String getFieldPath() {
            return fieldPath;
        }
    }

    private static String fieldPath(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof co.astrada.client.FieldPathException) {
                return ((co.astrada.client.FieldPathException) t).getPath();
            }
        }
        return null;
    }

    /** The cardholder, for {@code cardholder.updated}; else null. */
    public Cardholder getCardholder() {
        return isType(CARDHOLDER_UPDATED) ? getData(Cardholder.class) : null;
    }

    /**
     * The body read as {@code eventType}'s class ({@link EventType#getDataType()}): its model, or
     * {@code JsonObject} for a deprecated constant or an event type this SDK does not know. Reads the
     * body whatever this delivery's type is; check {@link #getType()} or use {@link WebhookHandler}.
     *
     * @throws WebhookPayloadException the body does not fit, with the field's path
     */
    @SuppressWarnings("unchecked")
    public <T> T getData(EventType<T> eventType) {
        if (eventType.getDataType() == JsonObject.class) {
            return (T) getData();
        }
        if (eventType == EventType.TRANSACTION_MESSAGE_CREATED && co.astrada.client.Strictness.isStrict()
                && !getData().has("_links")) {
            return (T) transactionMessageWithoutLinks();
        }
        return getData(eventType.getDataType());
    }

    /**
     * A transactionmessage.created body has no {@code _links} (real deliveries, sandbox 2026-12-01),
     * though the API resource requires them. In strict mode every other field is still checked: a copy
     * with a stand-in link is read strictly, then the body as sent is read without the stand-in, so the
     * result keeps {@code getLinks()} null and writes no link that was not sent.
     */
    private TransactionMessage transactionMessageWithoutLinks() {
        // Outside the try, so a payload error from getData() itself (the body is not a JSON object)
        // reaches the caller as it is, not re-wrapped as "does not fit TransactionMessage". Both
        // callers read getData() first today; this keeps a later caller from changing that.
        JsonObject check = getData().deepCopy();
        try {
            // The stand-in link reads nothing from the body, so a malformed id (null, an object, an
            // array) is reported by the model's own check below as a payload error naming "id".
            JsonObject self = new JsonObject();
            self.addProperty("href", "/transaction-messages/stand-in");
            JsonObject links = new JsonObject();
            links.add("self", self);
            check.add("_links", links);
            JSON.getGson().fromJson(check, TransactionMessage.class);
        } catch (RuntimeException e) {
            throw new WebhookPayloadException("The webhook body (" + this.type + ") does not fit "
                    + "TransactionMessage: " + e.getMessage(), e, fieldPath(e));
        }
        return co.astrada.client.Strictness.read(false, () -> getData(TransactionMessage.class));
    }

    /** The transaction, for {@code transaction.created} and {@code transaction.updated}; else null. */
    public Transaction getTransaction() {
        return isType(TRANSACTION_CREATED, TRANSACTION_UPDATED) ? getData(Transaction.class) : null;
    }

    /**
     * The short-form messages in a {@code transaction.created} or {@code transaction.updated} body's
     * {@code _embedded.messages}, with {@code dateTime} typed; an empty list for other events or
     * when the body has none. {@link #getMessages()} reads every field of them as a model.
     */
    public List<TransactionWebhookMessage> getTransactionMessages() {
        if (!isType(TRANSACTION_CREATED, TRANSACTION_UPDATED)) {
            return Collections.emptyList();
        }
        JsonElement embedded = getData().get("_embedded");
        JsonElement messages = embedded != null && embedded.isJsonObject()
                ? embedded.getAsJsonObject().get("messages") : null;
        if (messages == null || !messages.isJsonArray()) {
            return Collections.emptyList();
        }
        List<TransactionWebhookMessage> out = new ArrayList<>();
        for (JsonElement m : (JsonArray) messages) {
            if (m.isJsonObject()) {
                out.add(new TransactionWebhookMessage(m.getAsJsonObject()));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * The messages a {@code transaction.created} or {@code transaction.updated} body carries in
     * {@code _embedded.messages}, read as the SDK's model of them, with every field the webhook
     * sends (amounts, {@code superseded}, {@code bankData} and the rest). Empty, never null, for
     * other event types (one class serves every event type, so the accessor is on all of them) and
     * when the body has no messages.
     *
     * <p>A body or message of the wrong shape never makes it throw. A field the model requires
     * but a message lacks reads as null, even in strict mode. A message that does not fit the
     * model (not a JSON object, or a field of the wrong type) is left out, as is everything when
     * the body is not a JSON object;
     * {@link #getData()} or {@link #getPayload()} still has it. {@code dateTime} is the text as sent:
     * {@link #getTransactionMessages()} gives it as a {@code TransactionDateTime}.
     */
    public List<TransactionWebhookPayloadMessage> getMessages() {
        if (!isType(TRANSACTION_CREATED, TRANSACTION_UPDATED)) {
            return Collections.emptyList();
        }
        JsonObject body;
        try {
            body = getData();
        } catch (WebhookPayloadException e) {
            return Collections.emptyList();
        }
        JsonElement embedded = body.get("_embedded");
        JsonElement messages = embedded != null && embedded.isJsonObject()
                ? embedded.getAsJsonObject().get("messages") : null;
        if (messages == null || !messages.isJsonArray()) {
            return Collections.emptyList();
        }
        List<TransactionWebhookPayloadMessage> out = new ArrayList<>();
        for (JsonElement m : (JsonArray) messages) {
            if (!m.isJsonObject()) {
                continue;
            }
            try {
                TransactionWebhookPayloadMessage message = co.astrada.client.Strictness.read(false,
                        () -> JSON.getGson().fromJson(m, TransactionWebhookPayloadMessage.class));
                if (message != null) {
                    out.add(message);
                }
            } catch (JsonParseException | IllegalArgumentException | IllegalStateException e) {
                // Does not fit the model: left out, as documented above. These are what Gson and
                // the model's own checks throw for a wrong shape (FieldPathException is an
                // IllegalArgumentException); anything else is a bug and is not hidden.
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** The transaction message, for {@code transactionmessage.created}; else null. */
    public TransactionMessage getTransactionMessage() {
        return isType(TRANSACTION_MESSAGE_CREATED) ? getData(EventType.TRANSACTION_MESSAGE_CREATED) : null;
    }

    /** The card subscription, for {@code cardsubscription.created} and {@code .updated}; else null. */
    public CardSubscription getCardSubscription() {
        return isType(CARD_SUBSCRIPTION_CREATED, CARD_SUBSCRIPTION_UPDATED) ? getData(CardSubscription.class) : null;
    }

    private boolean isType(String... types) {
        for (String t : types) {
            if (t.equals(type)) {
                return true;
            }
        }
        return false;
    }
}
