/*
 * Retrieve bank subscription: GET /bank-subscriptions/{bankSubscriptionId}
 * Client method: client.bankSubscriptions().get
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
import java.util.UUID;

public class GetBankSubscription {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID bankSubscriptionId = UUID.fromString("cccccccc-cccc-4ccc-8ccc-cccccccccccc");
        BankSubscription subscription = client.bankSubscriptions().get(bankSubscriptionId);
        System.out.println(subscription.getInstitutionName() + " " + subscription.getState());
        // endregion sample
    }
}
