/*
 * Create webhook: POST /webhooks
 * Client method: client.webhooks().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.WebhookCreateParams;
import co.astrada.client.model.WebhookCreateResult;
import java.net.URI;
import java.util.UUID;

public class CreateWebhook {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        WebhookCreateResult webhook = client.webhooks().create(new WebhookCreateParams()
            .url(URI.create("https://lumenfreight.example/astrada/webhooks"))
            .description("Lumen Freight transactions")
            .addEventTypesItem(WebhookCreateParams.EventTypesEnum.TRANSACTION_CREATED)
            .subaccountId(subaccountId));
        // Keep webhook.getSecret() in your secret store: it is returned only once.
        System.out.println("Created webhook " + webhook.getId());
        // endregion sample
    }
}
