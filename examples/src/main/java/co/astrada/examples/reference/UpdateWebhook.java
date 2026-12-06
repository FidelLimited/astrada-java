/*
 * Update webhook: PATCH /webhooks/{webhookId}
 * Client method: client.webhooks().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Webhook;
import co.astrada.client.model.WebhookUpdateParams;
import java.util.UUID;

public class UpdateWebhook {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID webhookId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
        Webhook webhook = client.webhooks().update(webhookId, new WebhookUpdateParams()
            .enabled(false));
        System.out.println("Enabled: " + webhook.getEnabled());
        // endregion sample
    }
}
