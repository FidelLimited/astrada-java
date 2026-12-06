/*
 * Simulate a transaction: POST /simulate/transactions
 * Client method: client.sandbox().simulateTransaction
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Sandbox only: client.sandbox() refuses to call production.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.SimulateTransactionAccepted;
import co.astrada.client.model.SimulateTransactionRequest;
import java.util.UUID;

public class SimulateTransaction {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID cardId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        SimulateTransactionRequest purchase = new SimulateTransactionRequest()
            .cardId(cardId) // an enrolled sandbox test card, such as 4242 4242 4242 4242
            .type(SimulateTransactionRequest.TypeEnum.AUTHORIZATION)
            .amount(4500) // minor units: 45.00
            .currency("USD");
        SimulateTransactionAccepted accepted = client.sandbox().simulateTransaction(purchase);
        System.out.println("Message " + accepted.getMessageId());
        // endregion sample
    }
}
