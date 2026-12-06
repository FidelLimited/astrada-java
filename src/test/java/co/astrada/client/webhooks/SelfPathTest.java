package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The self link's path is read with java.net.URI and compared segment by segment. */
class SelfPathTest {
    private static JsonObject withSelf(String href) {
        JsonObject self = new JsonObject();
        self.addProperty("href", href);
        JsonObject links = new JsonObject();
        links.add("self", self);
        JsonObject body = new JsonObject();
        body.add("_links", links);
        return body;
    }

    @Test
    void relativeAbsoluteAndPrefixedLinksFit() {
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/t1")));
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("https://api.astrada.co/transactions/t1")));
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("https://api.astrada.co/v1/transactions/t1?x=1#f")));
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("  /transactions/t1/  ")), "trimmed, one trailing slash");
        assertTrue(EventType.CARDHOLDER_UPDATED.fits(withSelf("/cards/c1/cardholder/")));
        assertFalse(EventType.CARDHOLDER_UPDATED.fits(withSelf("/cards//cardholder")));
    }

    @Test
    void otherResourcesAndBrokenShapesDoNotFit() {
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/transaction-messages/m1")));
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/t1/messages")));
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/")));
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/t1//")), "two trailing slashes");
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("transactions/t1")), "no slash before the resource");
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/xtransactions/t1")));
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/Transactions/t1")), "compared as it is");
        assertFalse(EventType.TRANSACTION_CREATED.fits(new JsonObject()));
    }

    @Test
    void encodedSegmentsAreComparedDecoded() {
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/a%20b")));
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("/%74ransactions/t1")), "%74 is t");
        // An encoded slash decodes to a slash, as URI.getPath has always read it.
        assertFalse(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/a%2Fb")));
        // A link URI cannot read is compared as it is.
        assertTrue(EventType.TRANSACTION_CREATED.fits(withSelf("/transactions/a b")));
    }

    /** The same answers as the pattern the self link was matched with before, over a set of paths. */
    @Test
    void sameAnswersAsThePreviousPattern() {
        List<String> template = EventType.segments("transactions/{id}");
        String[] paths = {"/transactions/t", "/transactions/t/", "/transactions/t//", "/transactions/", "/transactions",
            "transactions/t", "//transactions/t", "/a/transactions/t", "/a/transactions/t/b", "/xtransactions/t", "",
            "/", "/transactions/a b", "a/transactions/t", "/transactions/t?q"};
        for (String path : paths) {
            assertEquals(path.matches(".*/transactions/[^/]+/?"), EventType.endsWithSegments(path, template), path);
        }
    }
}
