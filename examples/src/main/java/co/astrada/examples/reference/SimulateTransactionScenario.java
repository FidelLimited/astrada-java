/*
 * Simulate a transaction scenario: POST /simulate/transaction/scenario
 * Client method: client.sandbox().simulateTransactionScenario
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Sandbox only: client.sandbox() refuses to call production.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.SimulateTransactionScenarioAccepted;
import co.astrada.client.model.SimulateTransactionScenarioRequest;
import java.util.UUID;

public class SimulateTransactionScenario {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID cardId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        SimulateTransactionScenarioAccepted accepted = client.sandbox().simulateTransactionScenario(
            new SimulateTransactionScenarioRequest()
                .scenario(SimulateTransactionScenarioRequest.ScenarioEnum.SIMPLE_PURCHASE)
                .cardId(cardId) // an enrolled sandbox test card, such as 4242 4242 4242 4242
                .subaccountId(subaccountId)
                .amount(1500) // minor units: 15.00
                .currency("USD"));
        System.out.println(accepted.getTransactions().size() + " transactions on " + accepted.getNetwork());
        // endregion sample
    }
}
