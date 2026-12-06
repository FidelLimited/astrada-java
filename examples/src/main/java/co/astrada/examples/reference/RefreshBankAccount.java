/*
 * Refresh bank account: POST /bank-accounts/{bankAccountId}/refresh
 * Client method: client.bankAccounts().refresh
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankAccountRefreshResult;
import java.util.UUID;

public class RefreshBankAccount {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID bankAccountId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        BankAccountRefreshResult result = client.bankAccounts().refresh(bankAccountId);
        System.out.println("Ask the user to sign in again at " + result.getHostedLink());
        // endregion sample
    }
}
