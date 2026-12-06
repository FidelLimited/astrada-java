package co.astrada.client.pagination;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The next link's query is read pair by pair, without a regular expression. */
class QueryParameterTest {
    @Test
    void findsTheFirstPairWithTheName() {
        assertEquals("abc", LinkedPage.queryParameter("/cards?cursor=abc&limit=10", "cursor"));
        assertEquals("10", LinkedPage.queryParameter("https://api.astrada.co/cards?cursor=abc&limit=10", "limit"));
        assertEquals("1", LinkedPage.queryParameter("/cards?offset=1&offset=2", "offset"));
    }

    @Test
    void emptyEntriesAreSkipped() {
        assertEquals("abc", LinkedPage.queryParameter("/cards?&&cursor=abc&", "cursor"));
        assertEquals("abc", LinkedPage.queryParameter("/cards?limit=1&&cursor=abc", "cursor"));
        assertNull(LinkedPage.queryParameter("/cards?&&", "cursor"));
        assertNull(LinkedPage.queryParameter("/cards?", "cursor"));
    }

    @Test
    void valuesAreDecoded() {
        assertEquals("a b+c/d=", LinkedPage.queryParameter("/cards?cursor=a+b%2Bc%2Fd%3D", "cursor"));
        assertEquals("x=y", LinkedPage.queryParameter("/cards?cursor=x=y", "cursor"));
        assertEquals("", LinkedPage.queryParameter("/cards?cursor", "cursor"));
        assertEquals("", LinkedPage.queryParameter("/cards?cursor=", "cursor"));
    }

    @Test
    void missingNamesAndLinksAreNull() {
        assertNull(LinkedPage.queryParameter(null, "cursor"));
        assertNull(LinkedPage.queryParameter("/cards", "cursor"));
        assertNull(LinkedPage.queryParameter("/cards?cursorx=1&xcursor=2", "cursor"));
    }
}
