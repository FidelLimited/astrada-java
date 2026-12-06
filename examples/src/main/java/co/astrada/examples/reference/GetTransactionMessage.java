/*
 * Retrieve transaction message: GET /transaction-messages/{transactionMessageId}
 * Client method: client.transactionMessages().get
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.TransactionMessage;
import java.util.UUID;

public class GetTransactionMessage {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID transactionMessageId = UUID.fromString("99999999-9999-4999-8999-999999999999");
        TransactionMessage message = client.transactionMessages().get(transactionMessageId);
        System.out.println(message.getMessageType() + " " + message.getTransactionAmount() + " "
            + message.getTransactionCurrency());
        // endregion sample
    }
}
