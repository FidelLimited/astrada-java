/*
 * Link enrolled cards to bank accounts (admin backfill): POST /bank-accounts/link-enrolled-cards
 * Client method: client.bankAccounts().linkEnrolledCards
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankAccountLinkCardsParams;
import co.astrada.client.model.BankAccountLinkCardsResult;
import java.util.UUID;

public class LinkEnrolledCards {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        BankAccountLinkCardsResult result = client.bankAccounts()
            .linkEnrolledCards(new BankAccountLinkCardsParams().subaccountId(subaccountId));
        System.out.println("Linked (bank account to cards): " + result.getLinked());
        // endregion sample
    }
}
