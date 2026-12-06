/*
 * Update a network bulk feed: PATCH /network-bulk-feeds/{networkBulkFeedId}
 * Client method: client.networkBulkFeeds().update
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.NetworkBulkFeedUpdateParams;
import co.astrada.client.model.NetworkBulkFeeds;
import java.time.LocalDate;
import java.util.UUID;

public class UpdateNetworkBulkFeed {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        UUID networkBulkFeedId = UUID.fromString("77777777-7777-4777-8777-777777777777");
        NetworkBulkFeedUpdateParams changes = new NetworkBulkFeedUpdateParams()
            .transactionStartDate(LocalDate.of(2026, 7, 1));
        NetworkBulkFeeds feed = client.networkBulkFeeds().update(networkBulkFeedId, changes);
        System.out.println("Updated feed " + feed.getId() + " (" + feed.getState() + ")");
        // endregion sample
    }
}
