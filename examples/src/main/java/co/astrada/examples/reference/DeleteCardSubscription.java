/*
 * Delete card subscription: DELETE /card-subscriptions/{subscriptionId}
 * Client method: client.sandbox().deleteCardSubscription
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Sandbox only: client.sandbox() refuses to call production.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import java.util.UUID;

public class DeleteCardSubscription {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subscriptionId = UUID.fromString("33333333-3333-4333-8333-333333333333");
        client.sandbox().deleteCardSubscription(subscriptionId);
        System.out.println("Deleted card subscription " + subscriptionId);
        // endregion sample
    }
}
