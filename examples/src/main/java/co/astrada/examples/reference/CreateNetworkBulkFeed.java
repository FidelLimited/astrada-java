/*
 * Create network bulk feed: POST /network-bulk-feeds
 * Client method: client.networkBulkFeeds().create
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkFeedCreateAmex;
import co.astrada.client.model.NetworkBulkFeeds;
import java.util.UUID;

public class CreateNetworkBulkFeed {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID subaccountId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        NetworkBulkFeeds feed = client.networkBulkFeeds().create(new NetworkBulkFeedCreateAmex()
            .network(NetworkBulkFeedCreateAmex.NetworkEnum.AMEX)
            .networkReference("R123456")
            .subaccountId(subaccountId));
        System.out.println("Created feed " + feed.getId() + " (" + feed.getState() + ")");
        // endregion sample
    }
}
