package co.astrada.client.resources;

import co.astrada.client.ApiClient;
import co.astrada.client.model.Link;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMessage;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Helpers for a transaction's messages. Hand-written; not generated.
 *
 * <p>A transaction lists its messages as links ({@code _links.messages}), each ending in the
 * message id. {@link #messageIds(Transaction)} reads those ids, so you never parse a URL, and
 * {@code client.transactions().messages(transaction)} reads the messages themselves.
 *
 * <pre>{@code
 * for (UUID id : Transactions.messageIds(transaction)) {
 *     TransactionMessage message = client.transactionMessages().get(id);
 * }
 * List<TransactionMessage> messages = client.transactions().messages(transaction); // the same, sorted
 * }</pre>
 */
public final class Transactions {
    private Transactions() {}

    /**
     * The ids of the transaction's messages, in the order of its {@code _links.messages}; empty,
     * never null, when it has none.
     *
     * <p>Each id is the last segment of the link's path. A full URL or a bare path works, and so
     * does a link the API sent as a bare string (the SDK reads it as its {@code href}). A query
     * ({@code ?...}) or fragment ({@code #...}) and trailing slashes are ignored. A link with no
     * id (no {@code href}, or a last segment that is not an id) is skipped.
     *
     * @param transaction a transaction from the API or a webhook
     * @return the message ids, in link order
     */
    public static List<UUID> messageIds(Transaction transaction) {
        Objects.requireNonNull(transaction, "transaction");
        List<Link> links = transaction.getLinks() == null ? null : transaction.getLinks().getMessages();
        if (links == null) {
            return Collections.emptyList();
        }
        List<UUID> ids = new ArrayList<>();
        for (Link link : links) {
            UUID id = link == null ? null : idOf(link.getHref());
            if (id != null) {
                ids.add(id);
            }
        }
        return Collections.unmodifiableList(ids);
    }

    /** The last non-empty path segment of {@code href} as a UUID, or null. String methods only; no regular expressions. */
    static UUID idOf(String href) {
        if (href == null) {
            return null;
        }
        String path = href;
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        int fragment = path.indexOf('#');
        if (fragment >= 0) {
            path = path.substring(0, fragment);
        }
        int end = path.length();
        while (end > 0 && path.charAt(end - 1) == '/') {
            end--;
        }
        String last = path.substring(path.lastIndexOf('/', end - 1) + 1, end);
        if (last.isEmpty()) {
            return null;
        }
        try {
            UUID id = UUID.fromString(last);
            // UUID.fromString accepts short forms such as "1-2-3-4-5"; an id is the canonical form.
            return id.toString().equalsIgnoreCase(last) ? id : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Reads each of the transaction's messages ({@link #messageIds(Transaction)}), one call at a
     * time, and returns them sorted by {@code createdDateTime} (when Astrada recorded each one),
     * oldest first. A message whose {@code createdDateTime} is missing goes last; messages with the
     * same time keep their link order. A link with no readable id is skipped (see
     * {@link #messageIds(Transaction)}), so the result can hold fewer messages than
     * {@code _links.messages} has links. An error from a read is thrown as it is.
     * {@code client.transactions().messages(transaction)} calls this.
     */
    static List<TransactionMessage> messages(ApiClient client, Transaction transaction) {
        Objects.requireNonNull(client, "client");
        Objects.requireNonNull(transaction, "transactions().messages: transaction is required");
        List<TransactionMessage> messages = new ArrayList<>();
        // One at a time, which stays well clear of rate limits.
        for (UUID id : messageIds(transaction)) {
            messages.add(client.transactionMessages().get(id));
        }
        // List.sort is stable, so equal times keep link order.
        messages.sort(Comparator.comparing(Transactions::recordedAt, Comparator.nullsLast(Comparator.naturalOrder())));
        return Collections.unmodifiableList(messages);
    }

    private static Instant recordedAt(TransactionMessage message) {
        OffsetDateTime at = message == null ? null : message.getCreatedDateTime();
        return at == null ? null : at.toInstant();
    }
}
