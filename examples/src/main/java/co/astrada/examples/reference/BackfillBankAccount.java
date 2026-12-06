/*
 * Backfill bank account history: POST /bank-accounts/{bankAccountId}/backfill
 * Client method: client.bankAccounts().backfill
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Needs the banking:admin scope.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankAccountBackfillParams;
import co.astrada.client.model.BankAccountBackfillResult;
import java.time.LocalDate;
import java.util.UUID;

public class BackfillBankAccount {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID bankAccountId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        BankAccountBackfillParams period = new BankAccountBackfillParams()
            .startDate(LocalDate.of(2026, 6, 13))
            .endDate(LocalDate.of(2026, 6, 27));
        BankAccountBackfillResult result = client.bankAccounts().backfill(bankAccountId, period);
        System.out.println(result.getTransactionsProcessed() + " transactions, "
            + result.getMatchesFound() + " matches");
        // endregion sample
    }
}
