package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The login's scope field is read into words without a regular expression (Astrada.scopesOf). */
class ScopesOfTest {
    @Test
    void wordsBetweenAnyRunOfWhitespace() {
        assertEquals(List.of("cards:read", "cards:write"), Astrada.scopesOf("cards:read cards:write"));
        assertEquals(List.of("a", "b", "c", "d", "e"), Astrada.scopesOf("a  b\tc\r\nd\u000B\fe"));
        assertEquals(List.of("a", "b"), Astrada.scopesOf("  a   b  "));
    }

    @Test
    void noWordsInAnEmptyOrBlankField() {
        assertEquals(List.of(), Astrada.scopesOf(""));
        assertEquals(List.of(), Astrada.scopesOf(" \t\n"));
    }

    @Test
    void otherCharactersStayInTheWord() {
        // The same split as "\\s+": a no-break space or a comma does not separate scopes.
        assertEquals(List.of("a\u00A0b", "c,d"), Astrada.scopesOf("a\u00A0b c,d"));
    }
}
