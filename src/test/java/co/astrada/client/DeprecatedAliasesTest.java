package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The 2.x names kept in 3.x as deprecated aliases return what their 3.0 names return. */
class DeprecatedAliasesTest {
    @Test
    @SuppressWarnings("deprecation")
    void getResponseBodyIsGetRaw() throws Exception {
        String body = "{\"title\":\"Not Found\",\"detail\":\"Subaccount not found\",\"code\":\"NOT_FOUND\"}";
        Map<String, List<String>> headers = Collections.singletonMap("Content-Type",
                Collections.singletonList("application/problem+json"));
        ApiException e = ApiException.forStatus("Not Found", null, 404, headers, body);
        assertEquals(body, e.getRaw());
        assertEquals(e.getRaw(), e.getResponseBody());
        assertEquals(e.getCode(), e.getErrorCode());

        ApiException noResponse = ApiException.forIOException(new java.io.IOException("refused"));
        assertNull(noResponse.getRaw());
        assertNull(noResponse.getResponseBody());

        assertTrue(AstradaException.class.getMethod("getResponseBody").isAnnotationPresent(Deprecated.class));
    }
}
