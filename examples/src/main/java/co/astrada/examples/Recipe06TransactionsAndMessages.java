/*
 * Recipe 6: page through a subaccount's transactions and read each one's messages.
 *
 * A transaction is the summary (status, amounts, merchant). Its messages are what the card
 * network sent: the authorization, then the clearing, a reversal or a refund. This reads every
 * transaction of a subaccount, page by page (newest first: `order("desc")`, by `createdAt`), and
 * for each one reads its messages with `client.transactions().messages(transaction)`, which reads
 * each message its `_links.messages` lists and returns them in the order Astrada recorded them
 * (`createdDateTime`). `Transactions.messageIds(transaction)` gives the ids alone.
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
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionDateTime;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.resources.ListTransactionsRequest;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public final class Recipe06TransactionsAndMessages {
    private Recipe06TransactionsAndMessages() {}

    // cookbook:start message-ids
    // The message ids are the last path segment of each _links.messages link.
    // Transactions.messageIds(transaction) gives them in link order, so this code parses no
    // URLs; client.transactions().messages(transaction) uses it.

    /** One transaction and its messages. */
    public static final class TransactionWithMessages {
        public final Transaction transaction;
        public final List<TransactionMessage> messages;

        TransactionWithMessages(Transaction transaction, List<TransactionMessage> messages) {
            this.transaction = transaction;
            this.messages = messages;
        }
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
            // One call per message, one at a time, which stays well clear of rate limits. Sorted by
            // createdDateTime; a message without one goes last.
            List<TransactionMessage> messages = client.transactions().messages(transaction);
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
