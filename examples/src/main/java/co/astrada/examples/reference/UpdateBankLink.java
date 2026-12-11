/*
 * Complete bank link: PATCH /bank-links/{bankLinkId}
 * Client method: client.bankLinks().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankLink;
import co.astrada.client.model.BankLinkUpdateParams;

public class UpdateBankLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        BankLink link = client.bankLinks().update("lumen-freight-bank-link-0001", new BankLinkUpdateParams()
            .state(BankLinkUpdateParams.StateEnum.COMPLETED));
        System.out.println("State: " + link.getState());
        // endregion sample
    }
}
