/*
 * Create subaccount: POST /subaccounts
 * Client method: client.subaccounts().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.CreateSubaccountConfigurations;
import co.astrada.client.model.CreateSubaccountConfigurationsMASTERCARD;
import co.astrada.client.model.CreateSubaccountConfigurationsVISA;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.SubaccountCreateParams;
import java.util.Arrays;

public class CreateSubaccount {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        Subaccount subaccount = client.subaccounts().create(new SubaccountCreateParams()
            .name("Lumen Freight")
            .configurations(new CreateSubaccountConfigurations()
                .VISA(new CreateSubaccountConfigurationsVISA().countries(Arrays.asList("USA", "CAN")))
                .MASTERCARD(new CreateSubaccountConfigurationsMASTERCARD().countries(Arrays.asList("USA")))));
        System.out.println("Created subaccount " + subaccount.getId());
        // endregion sample
    }
}
