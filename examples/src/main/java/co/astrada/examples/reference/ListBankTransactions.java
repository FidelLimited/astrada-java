/*
 * List bank transactions: GET /bank-transactions/{subaccountId}
 * Client method: client.bankTransactions().list
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankTransaction;
import co.astrada.client.resources.ListBankTransactionsRequest;
import co.astrada.client.resources.Page;
import java.util.UUID;

public class ListBankTransactions {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        Page<BankTransaction> page = client.bankTransactions().list(ListBankTransactionsRequest.builder()
            .subaccountId(subaccountId)
            .limit(10)
            .build());
        for (BankTransaction transaction : page.getItems()) {
            System.out.println(transaction.getDate() + " " + transaction.getAmount() + " "
                + transaction.getCurrency() + " " + transaction.getDescription());
        }
        // endregion sample
    }
}
