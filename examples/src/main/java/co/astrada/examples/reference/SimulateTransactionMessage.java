/*
 * Simulate a transaction message: POST /simulate/transactions/{transactionId}
 * Client method: client.sandbox().simulateTransactionMessage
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
import co.astrada.client.model.SimulateTransactionMessageRequest;
import java.util.UUID;

public class SimulateTransactionMessage {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID transactionId = UUID.fromString("88888888-8888-4888-8888-888888888888");
        SimulateTransactionMessageRequest settlement = new SimulateTransactionMessageRequest()
            .type(SimulateTransactionMessageRequest.TypeEnum.SETTLEMENT);
        SimulateTransactionAccepted accepted = client.sandbox().simulateTransactionMessage(
            transactionId, settlement);
        System.out.println("Message " + accepted.getMessageId());
        // endregion sample
    }
}
