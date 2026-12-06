/*
 * List a card's 3DS verifications: GET /card-verifications/3ds
 * Client method: client.cardVerifications().list
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.CardVerification;
import co.astrada.client.resources.ListCardVerificationsRequest;
import co.astrada.client.resources.Page;
import java.util.UUID;

public class ListCardVerifications {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID cardId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        Page<CardVerification> page = client.cardVerifications().list(ListCardVerificationsRequest.builder()
            .cardId(cardId)
            .build());
        for (CardVerification verification : page.getItems()) {
            System.out.println(verification.getId() + " " + verification.getState());
        }
        // endregion sample
    }
}
