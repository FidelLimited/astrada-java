/*
 * Simulate a Mastercard bulk file: POST /simulate/ingestion/smartdata
 * Client method: client.sandbox().simulateBulkFeedFile (BulkFeedType.SMARTDATA)
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Sandbox only: client.sandbox() refuses to call production.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.SimulateBulkFeedFileParams;
import co.astrada.client.sandbox.BulkFeedType;

public class SimulateBulkFeedFileSmartdata {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        String networkReference = "G1234567"; // the networkReference of one of your SMARTDATA feeds
        client.sandbox().simulateBulkFeedFile(BulkFeedType.SMARTDATA, new SimulateBulkFeedFileParams()
            .networkReference(networkReference)
            .cardCount(5)); // cards from the start of the sandbox test card pool
        System.out.println("Delivered a file for feed " + networkReference + "; its cards follow shortly");
        // endregion sample
    }
}
