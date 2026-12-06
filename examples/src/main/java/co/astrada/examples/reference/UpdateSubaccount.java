/*
 * Update subaccount configurations: PATCH /subaccounts/{subaccountId}
 * Client method: client.subaccounts().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.CustomerEnrollmentPolicy;
import co.astrada.client.model.SubaccountUpdateParams;
import co.astrada.client.model.SubaccountUpdateResult;
import java.util.UUID;

public class UpdateSubaccount {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        SubaccountUpdateParams changes = new SubaccountUpdateParams()
            .enrollmentPolicy(new CustomerEnrollmentPolicy()
                .bankEnrollment(CustomerEnrollmentPolicy.BankEnrollmentEnum.ON)
                .bulkEnrollment(CustomerEnrollmentPolicy.BulkEnrollmentEnum.SUGGESTED));
        SubaccountUpdateResult updated = client.subaccounts().update(subaccountId, changes);
        System.out.println("Updated " + updated.getName() + " at " + updated.getUpdatedAt());
        // endregion sample
    }
}
