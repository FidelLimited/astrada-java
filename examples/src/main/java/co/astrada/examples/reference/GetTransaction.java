/*
 * Retrieve transaction: GET /transactions/{transactionId}
 * Client method: client.transactions().get
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Transaction;
import java.util.UUID;

public class GetTransaction {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID transactionId = UUID.fromString("88888888-8888-4888-8888-888888888888");
        Transaction transaction = client.transactions().get(transactionId);
        System.out.println(transaction.status() + " " + transaction.getTransactionSettledAmount() + " "
            + transaction.getTransactionCurrency());
        // endregion sample
    }
}
