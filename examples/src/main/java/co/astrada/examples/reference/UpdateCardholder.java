/*
 * Update cardholder information: PATCH /cards/{cardId}/cardholder
 * Client method: client.cards().updateCardholder
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Cardholder;
import co.astrada.client.model.CardholderUpdateParams;
import java.util.UUID;

public class UpdateCardholder {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID cardId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        Cardholder cardholder = client.cards().updateCardholder(cardId, new CardholderUpdateParams()
            .subaccountId(subaccountId)
            .firstName("Avery")
            .lastName("Quinn")
            .email("avery.quinn@lumenfreight.example"));
        System.out.println("Updated " + cardholder.getEmail());
        // endregion sample
    }
}
