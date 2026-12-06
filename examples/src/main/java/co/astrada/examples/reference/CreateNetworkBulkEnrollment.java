/*
 * Create network bulk enrollment: POST /network-bulk-enrollments
 * Client method: client.networkBulkEnrollments().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkCompanyParams;
import co.astrada.client.model.NetworkBulkEnrollmentCreateParams;
import co.astrada.client.model.NetworkBulkEnrollmentCreateParamsCardAdmin;
import co.astrada.client.model.NetworkBulkEnrollmentCreateParamsConsent;
import co.astrada.client.resources.NetworkBulkEnrollmentCreated;
import java.util.UUID;

public class CreateNetworkBulkEnrollment {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID requestId = UUID.fromString("ffffffff-ffff-4fff-8fff-ffffffffffff");
        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        NetworkBulkEnrollmentCreateParams request = new NetworkBulkEnrollmentCreateParams()
            .requestId(requestId)
            .subaccountId(subaccountId)
            .network(NetworkBulkEnrollmentCreateParams.NetworkEnum.MASTERCARD)
            .bin("51075500")
            .company(new NetworkBulkCompanyParams().legalName("Lumen Freight, Inc."))
            .cardAdmin(new NetworkBulkEnrollmentCreateParamsCardAdmin()
                .name("Avery Quinn")
                .email("avery.quinn@lumenfreight.example"))
            .cardCountBand(NetworkBulkEnrollmentCreateParams.CardCountBandEnum.BAND_251_1000)
            .outreach(NetworkBulkEnrollmentCreateParams.OutreachEnum.ASTRADA)
            .consent(new NetworkBulkEnrollmentCreateParamsConsent()
                .accepted(true)
                .version("kickoff-consent-v2"));
        NetworkBulkEnrollmentCreated created = client.networkBulkEnrollments().create(request);
        if (created.getKind() == NetworkBulkEnrollmentCreated.Kind.NETWORK_BULK_ENROLLMENT) {
            System.out.println("Requested " + created.getNetworkBulkEnrollment().getId());
        } else {
            System.out.println("Already open: " + created.getNetworkBulkEnrollmentSummary().getId());
        }
        // endregion sample
    }
}
