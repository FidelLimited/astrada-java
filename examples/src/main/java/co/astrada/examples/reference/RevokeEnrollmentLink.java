/*
 * Revoke enrollment link: POST /enrollment-links/{linkId}/revoke
 * Client method: client.enrollmentLinks().revoke
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.EnrollmentLink;
import java.util.UUID;

public class RevokeEnrollmentLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID linkId = UUID.fromString("55555555-5555-4555-8555-555555555555");
        EnrollmentLink link = client.enrollmentLinks().revoke(linkId);
        System.out.println("State: " + link.getState());
        // endregion sample
    }
}
