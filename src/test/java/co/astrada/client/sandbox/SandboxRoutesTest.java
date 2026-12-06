package co.astrada.client.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The sandbox-only route table is matched segment by segment, without regular expressions. */
class SandboxRoutesTest {
    @Test
    void eachRouteMatchesARealPathAndNothingLonger() {
        assertTrue(SandboxRoutes.matches("DELETE", "/subaccounts/s1"));
        assertTrue(SandboxRoutes.matches("DELETE", "/card-subscriptions/c1"));
        assertTrue(SandboxRoutes.matches("POST", "/simulate/transactions"));
        assertTrue(SandboxRoutes.matches("POST", "/simulate/transactions/t1"));
        assertFalse(SandboxRoutes.matches("GET", "/subaccounts/s1"), "another method");
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts/s1/extra"));
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts"));
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts/"), "an empty segment is not an id");
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts/s1/"), "a trailing slash adds a segment");
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts//s1"));
        assertFalse(SandboxRoutes.matches("DELETE", "subaccounts/s1"), "no leading slash");
    }

    @Test
    void aDecodedSegmentCanHoldAnyCharacterButSlash() {
        // ApiClient.request decodes the path before the check: %20 arrives as a space, %2F as "/".
        assertTrue(SandboxRoutes.matches("DELETE", "/subaccounts/a b:c"));
        assertFalse(SandboxRoutes.matches("DELETE", "/subaccounts/a/b"));
    }

    @Test
    void aPartlyTemplatedSegmentKeepsItsLiteralText() {
        assertTrue(SandboxRoutes.pathFits("/jobs/{jobId}:cancel", "/jobs/j1:cancel"));
        assertTrue(SandboxRoutes.pathFits("/jobs/{jobId}:cancel", "/jobs/a:cancel:cancel"));
        assertFalse(SandboxRoutes.pathFits("/jobs/{jobId}:cancel", "/jobs/:cancel"), "the id is empty");
        assertFalse(SandboxRoutes.pathFits("/jobs/{jobId}:cancel", "/jobs/j1:cancelled"));
        assertTrue(SandboxRoutes.pathFits("/x/{a}-{b}", "/x/1-2"));
        assertTrue(SandboxRoutes.pathFits("/x/{a}-{b}", "/x/1-2-3"));
        assertFalse(SandboxRoutes.pathFits("/x/{a}-{b}", "/x/1-"));
        assertFalse(SandboxRoutes.pathFits("/x/{a}-{b}", "/x/-2"));
        assertTrue(SandboxRoutes.pathFits("/x/{a}{b}", "/x/12"));
        assertFalse(SandboxRoutes.pathFits("/x/{a}{b}", "/x/1"), "each parameter takes one character at least");
        assertTrue(SandboxRoutes.pathFits("/x/p{a}q", "/x/pzq"));
        assertFalse(SandboxRoutes.pathFits("/x/p{a}q", "/x/pq"));
    }

    @Test
    void segmentsKeepEmptyOnes() {
        assertEquals(List.of("", "a", "", "b", ""), SandboxRoutes.segments("/a//b/"));
        assertEquals(List.of(""), SandboxRoutes.segments(""));
    }

    /** The same answers as the anchored patterns the table used to hold, over a set of paths. */
    @Test
    void sameAnswersAsThePreviousPatterns() {
        String[] templates = {"/subaccounts/{id}", "/simulate/transactions", "/jobs/{jobId}:cancel", "/x/{a}-{b}",
            "/webhooks/{webhookId}/test-data"};
        String[] paths = {"/subaccounts/s1", "/subaccounts/", "/subaccounts/s1/", "/subaccounts/a b", "/subaccounts",
            "/simulate/transactions", "/simulate/transactions/", "/simulate/transactionsx", "/jobs/j:cancel",
            "/jobs/:cancel", "/jobs/j:cancel/", "/x/a-b", "/x/a--b", "/x/-", "/x/a-", "/webhooks/w/test-data",
            "/webhooks//test-data", "/webhooks/w/test-data/x", "", "/", "//"};
        for (String template : templates) {
            String pattern = "^" + template.replaceAll("\\{[^{}/]+\\}", "[^/]+") + "$";
            for (String path : paths) {
                assertEquals(path.matches(pattern), SandboxRoutes.pathFits(template, path), template + " " + path);
            }
        }
    }

    @Test
    void trailingRunsAreTrimmed() {
        assertEquals("https://h", SandboxGuard.trimTrailing("https://h///", '/'));
        assertEquals("https://h/a", SandboxGuard.trimTrailing("https://h/a", '/'));
        assertEquals("", SandboxGuard.trimTrailing("///", '/'));
        assertEquals("", SandboxGuard.trimTrailing("", '/'));
        assertEquals("api.astrada.co", SandboxGuard.trimTrailing("api.astrada.co..", '.'));
        assertTrue(SandboxGuard.isOtherAstradaHost("https://api.astrada.co./"), "a trailing dot is the same host");
    }
}
