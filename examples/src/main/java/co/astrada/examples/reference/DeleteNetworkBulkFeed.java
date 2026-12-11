/*
 * Delete network bulk feed: DELETE /network-bulk-feeds/{networkBulkFeedId}
 * Client method: client.sandbox().deleteNetworkBulkFeed
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Sandbox only: client.sandbox() refuses to call production.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import java.util.UUID;

public class DeleteNetworkBulkFeed {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID networkBulkFeedId = UUID.fromString("66666666-6666-4666-8666-666666666666");
        client.sandbox().deleteNetworkBulkFeed(networkBulkFeedId);
        System.out.println("Deleted network bulk feed " + networkBulkFeedId);
        // endregion sample
    }
}
