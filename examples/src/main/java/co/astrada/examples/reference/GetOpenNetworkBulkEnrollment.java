/*
 * Check for an open network bulk enrollment: GET /network-bulk-enrollments/open
 * Client method: client.networkBulkEnrollments().getOpen
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkEnrollmentOpen;
import co.astrada.client.resources.GetOpenNetworkBulkEnrollmentRequest;
import java.util.UUID;

public class GetOpenNetworkBulkEnrollment {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        GetOpenNetworkBulkEnrollmentRequest request = GetOpenNetworkBulkEnrollmentRequest.builder()
            .subaccountId(subaccountId)
            .network("MASTERCARD")
            .bin("51075500")
            .build();
        NetworkBulkEnrollmentOpen open = client.networkBulkEnrollments().getOpen(request);
        System.out.println("Open: " + open.getOpen());
        // endregion sample
    }
}
