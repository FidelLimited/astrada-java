/*
 * Create bank link: POST /bank-links
 * Client method: client.bankLinks().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankLink;
import co.astrada.client.model.BankLinkCreateParams;
import java.util.UUID;

public class CreateBankLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        BankLink link = client.bankLinks().create(new BankLinkCreateParams()
            .id("lumen-freight-bank-link-0001")
            .subaccountId(subaccountId));
        System.out.println("Open the bank sign-in at " + link.getHostedLink());
        // endregion sample
    }
}
