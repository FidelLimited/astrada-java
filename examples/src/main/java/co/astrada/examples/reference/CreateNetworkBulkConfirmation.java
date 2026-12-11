/*
 * Create network bulk confirmation: POST /network-bulk-confirmations
 * Client method: client.networkBulkEnrollments().createConfirmation
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkCompanyParams;
import co.astrada.client.model.NetworkBulkConfirmationCreateParams;
import co.astrada.client.model.NetworkBulkConfirmationCreateParamsCardAdmin;
import co.astrada.client.resources.NetworkBulkConfirmationCreated;
import java.util.UUID;

public class CreateNetworkBulkConfirmation {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID requestId = UUID.fromString("ffffffff-ffff-4fff-8fff-ffffffffffff");
        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        NetworkBulkConfirmationCreated created = client.networkBulkEnrollments().createConfirmation(
            new NetworkBulkConfirmationCreateParams()
                .requestId(requestId)
                .subaccountId(subaccountId)
                .network(NetworkBulkConfirmationCreateParams.NetworkEnum.MASTERCARD)
                .bin("55555555")
                .company(new NetworkBulkCompanyParams().legalName("Lumen Freight, Inc."))
                .cardAdmin(new NetworkBulkConfirmationCreateParamsCardAdmin()
                    .name("Avery Quinn")
                    .email("avery.quinn@lumenfreight.example")));
        if (created.getKind() == NetworkBulkConfirmationCreated.Kind.NETWORK_BULK_CONFIRMATION) {
            System.out.println("Confirmation " + created.getNetworkBulkConfirmation().getId());
        } else {
            System.out.println("Already open: " + created.getNetworkBulkConfirmationSummary().getId());
        }
        // endregion sample
    }
}
