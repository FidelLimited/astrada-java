/*
 * Delete bank link: DELETE /bank-links/{bankLinkId}
 * Client method: client.bankLinks().delete
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Needs the banking:admin scope.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;

public class DeleteBankLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        String bankLinkId = "lumen-freight-bank-link-0001";
        client.bankLinks().delete(bankLinkId);
        System.out.println("Deleted bank link " + bankLinkId);
        // endregion sample
    }
}
