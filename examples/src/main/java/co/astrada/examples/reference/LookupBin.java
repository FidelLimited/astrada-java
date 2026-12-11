/*
 * Lookup card information by BIN: GET /bin-lookup
 * Client method: client.binLookup().lookup
 *
 * The API reference shows the part between the region markers as this operation's Java SDK sample.
 * Run it with sandbox credentials in ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID and ASTRADA_CLIENT_SECRET.
 */
package co.astrada.examples.reference;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.BinLookup;

public class LookupBin {
    public static void main(String[] args) {
        // region sample
        ApiClient client = Astrada.builder()
            .environment(Environment.SANDBOX)
            .credentials(System.getenv("ASTRADA_ACCOUNT_ID"), System.getenv("ASTRADA_CLIENT_ID"),
                System.getenv("ASTRADA_CLIENT_SECRET"))
            .build();

        // A BIN is the first 6 to 11 digits of a card number; send more for a closer match.
        BinLookup bin = client.binLookup().lookup("424242");
        System.out.println(bin.getNetwork() + " " + bin.getType() + " card from " + bin.getIssuerCountry());
        // endregion sample
    }
}
