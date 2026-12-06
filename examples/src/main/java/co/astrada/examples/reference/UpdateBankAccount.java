/*
 * Update bank account: PATCH /bank-accounts/{bankAccountId}
 * Client method: client.bankAccounts().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BankAccountCardsUpdate;
import co.astrada.client.model.BankAccountUpdateResult;
import java.util.Arrays;
import java.util.UUID;

public class UpdateBankAccount {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID cardId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        UUID bankAccountId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        BankAccountCardsUpdate changes = new BankAccountCardsUpdate().cardIds(Arrays.asList(cardId));
        BankAccountUpdateResult result = client.bankAccounts().update(bankAccountId, changes);
        System.out.println("Linked cards: " + result.getCardIds());
        // endregion sample
    }
}
