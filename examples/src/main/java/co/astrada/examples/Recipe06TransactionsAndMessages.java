/*
 * Recipe 6: page through a subaccount's transactions and read each one's messages.
 *
 * A transaction is the summary (status, amounts, merchant). Its messages are what the card
 * network sent: the authorization, then the clearing, a reversal or a refund. This reads every
 * transaction of a subaccount, page by page (newest first: `order("desc")`, by `createdAt`), and
 * for each one fetches the messages its `_links.messages` lists, in the order Astrada recorded
 * them (`createdDateTime`).
 *
 * A message's `dateTime` is the network's own value: Mastercard sends the merchant's local time
 * with no time zone, and clearings often carry 23:59:59 on their date. It is a TransactionDateTime
 * here (hasOffset() says which), and the transaction's transactionOccurrenceDate is the day of the
 * purchase.
 *
 * Scopes: transactions:read, transaction-messages:read.
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe06TransactionsAndMessages
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), ASTRADA_SUBACCOUNT_ID, and optionally
 *          MAX_TRANSACTIONS (default 20).
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Link;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionDateTime;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.resources.ListTransactionsRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public final class Recipe06TransactionsAndMessages {
    private Recipe06TransactionsAndMessages() {}

    // cookbook:start message-ids
    /** One transaction and its messages. */
    public static final class TransactionWithMessages {
        public final Transaction transaction;
        public final List<TransactionMessage> messages;

        TransactionWithMessages(Transaction transaction, List<TransactionMessage> messages) {
            this.transaction = transaction;
            this.messages = messages;
        }
    }

    /** The message id at the end of a link. (A link sent as a bare path is read as its href.) */
    public static UUID messageIdOf(Link link) {
        String href = link.getHref() == null ? "" : link.getHref();
        int question = href.indexOf('?');
        int end = question < 0 ? href.length() : question;
        while (end > 0 && href.charAt(end - 1) == '/') {
            end--;
        }
        String last = href.substring(href.lastIndexOf('/', end - 1) + 1, end);
        if (last.isEmpty()) {
            throw new IllegalArgumentException("No message id in link " + href);
        }
        return UUID.fromString(last);
    }

    // cookbook:end message-ids
    // cookbook:start transactions-with-messages
    /**
     * Hands each transaction of the subaccount, with its messages, to {@code each}. Pages are fetched
     * as the loop reaches them, and {@code maxTransactions} (null for all) stops it early.
     */
    public static void forEachTransaction(ApiClient client, UUID subaccountId, Integer maxTransactions,
            Consumer<TransactionWithMessages> each) {
        int seen = 0;
        for (Transaction transaction : client.transactions().listAll(ListTransactionsRequest.builder()
                .subaccountId(subaccountId).order("desc").limit(50).build())) {
            List<TransactionMessage> messages = new ArrayList<>();
            // One call per message, one at a time, which stays well clear of rate limits.
            List<Link> links = transaction.getLinks() == null ? null : transaction.getLinks().getMessages();
            for (Link link : links == null ? List.<Link>of() : links) {
                messages.add(client.transactionMessages().get(messageIdOf(link)));
            }
            // A message without createdDateTime goes last rather than failing the sort.
            messages.sort(Comparator.comparing(TransactionMessage::getCreatedDateTime,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            each.accept(new TransactionWithMessages(transaction, messages));
            seen++;
            if (maxTransactions != null && seen >= maxTransactions) {
                break; // stops reading pages
            }
        }
    }
    // cookbook:end transactions-with-messages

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
        int max = Integer.parseInt(System.getenv().getOrDefault("MAX_TRANSACTIONS", "20"));
        // cookbook:start message-times
        forEachTransaction(clientFromEnv(), UUID.fromString(requireEnv("ASTRADA_SUBACCOUNT_ID")), max, item -> {
            Transaction t = item.transaction;
            System.out.println(t.getTransactionOccurrenceDate() + " " + t.getStatusRawValue() + " "
                    + t.getTransactionHoldAmount() + " " + t.getTransactionCurrency() + " " + t.getDescriptor());
            for (TransactionMessage message : item.messages) {
                TransactionDateTime when = message.getDateTime();
                String shown = when.hasOffset() ? when.toInstant().map(Object::toString).orElse(when.getRaw())
                        : when.getRaw() + " (local time)";
                System.out.println("   " + message.getMessageType() + " " + message.getResult() + " "
                        + message.getTransactionAmount() + " " + shown);
            }
        });
        // cookbook:end message-times
    }
}
