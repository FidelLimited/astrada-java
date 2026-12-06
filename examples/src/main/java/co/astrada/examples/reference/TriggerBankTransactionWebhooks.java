/*
 * Trigger bank transaction webhooks: POST /bank-transactions/{subaccountId}/webhooks
 * Client method: client.bankTransactions().triggerWebhooks
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Needs the banking:admin scope.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankTransactionWebhooksParams;
import co.astrada.client.model.BankTransactionWebhooksResult;
import java.util.Arrays;
import java.util.UUID;

public class TriggerBankTransactionWebhooks {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        UUID bankTransactionId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddd");
        BankTransactionWebhooksResult result = client.bankTransactions().triggerWebhooks(subaccountId,
            new BankTransactionWebhooksParams()
                .ids(Arrays.asList(bankTransactionId))
                .addWebhooksItem(BankTransactionWebhooksParams.WebhooksEnum.BANKTRANSACTION_CREATED));
        System.out.println("Emitted " + result.getEmitted() + " webhooks");
        // endregion sample
    }
}
