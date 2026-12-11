/*
 * Sync bank link: POST /bank-links/{bankLinkId}/sync
 * Client method: client.bankLinks().sync
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Needs the banking:admin scope.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankLinkSyncParams;
import co.astrada.client.model.BankLinkSyncResult;

public class SyncBankLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        BankLinkSyncResult result = client.bankLinks().sync("lumen-freight-bank-link-0001", new BankLinkSyncParams()
            .addWebhooksItem(BankLinkSyncParams.WebhooksEnum.BANKTRANSACTION_CREATED)
            .force(false));
        System.out.println(result.getMessage());
        // endregion sample
    }
}
