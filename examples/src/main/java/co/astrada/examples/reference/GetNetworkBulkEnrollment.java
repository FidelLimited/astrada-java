/*
 * Retrieve a network bulk enrollment: GET /network-bulk-enrollments/{networkBulkEnrollmentId}
 * Client method: client.networkBulkEnrollments().get
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkEnrollment;
import java.util.UUID;

public class GetNetworkBulkEnrollment {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID networkBulkEnrollmentId = UUID.fromString("66666666-6666-4666-8666-666666666666");
        NetworkBulkEnrollment enrollment = client.networkBulkEnrollments().get(networkBulkEnrollmentId);
        System.out.println("State: " + enrollment.getState());
        // endregion sample
    }
}
