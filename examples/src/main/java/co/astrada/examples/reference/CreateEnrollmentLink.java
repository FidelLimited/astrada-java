/*
 * Create enrollment link: POST /enrollment-links
 * Client method: client.enrollmentLinks().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.EnrollmentLinkCreateParams;
import co.astrada.client.model.EnrollmentLinkCreateResult;
import java.util.UUID;

public class CreateEnrollmentLink {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        UUID customerReferenceId = UUID.fromString("12121212-1212-4212-8212-121212121212");
        EnrollmentLinkCreateResult link = client.enrollmentLinks().create(new EnrollmentLinkCreateParams()
            .subaccountId(subaccountId)
            .kind(EnrollmentLinkCreateParams.KindEnum.CARDHOLDER)
            .customerReferenceId(customerReferenceId)
            .organizationName("Lumen Freight")
            .platformName("Northwind Travel"));
        System.out.println("Send the cardholder to " + link.getUrl());
        // endregion sample
    }
}
