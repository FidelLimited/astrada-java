/*
 * Update card subscription: PATCH /card-subscriptions/{subscriptionId}
 * Client method: client.cardSubscriptions().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.CardSubscriptionDeactivationReason;
import co.astrada.client.model.CardSubscriptionUpdateParams;
import java.util.UUID;

public class UpdateCardSubscription {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subscriptionId = UUID.fromString("33333333-3333-4333-8333-333333333333");
        CardSubscriptionUpdateParams changes = new CardSubscriptionUpdateParams()
            .state(CardSubscriptionUpdateParams.StateEnum.DEACTIVATED)
            .deactivationReason(CardSubscriptionDeactivationReason.CARDHOLDER_OFFBOARDED);
        CardSubscription subscription = client.cardSubscriptions().update(subscriptionId, changes);
        System.out.println("State: " + subscription.state());
        // endregion sample
    }
}
