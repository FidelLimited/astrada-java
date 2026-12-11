/*
 * Retrieve bank subscription by connection: GET /bank-subscriptions/by-connection/{connectionId}
 * Client method: client.bankSubscriptions().getByConnection
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Needs the banking:admin scope.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankSubscription;

public class GetBankSubscriptionByConnection {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        BankSubscription subscription = client.bankSubscriptions().getByConnection("conn_sample_0001");
        System.out.println(subscription.getId() + " " + subscription.getState());
        // endregion sample
    }
}
