/*
 * List subaccounts: GET /subaccounts
 * Client method: client.subaccounts().list
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Subaccount;
import co.astrada.client.resources.ListSubaccountsRequest;
import co.astrada.client.resources.Page;

public class ListSubaccounts {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        Page<Subaccount> page = client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build());
        for (Subaccount subaccount : page.getItems()) {
            System.out.println(subaccount.getId() + " " + subaccount.getName());
        }
        // endregion sample
    }
}
