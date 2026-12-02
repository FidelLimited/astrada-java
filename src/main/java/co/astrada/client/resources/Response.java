package co.astrada.client.resources;

import co.astrada.client.http.RetryInterceptor;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A call's result with its HTTP status and headers, from the {@code ...WithResponse} methods.
 * Hand-written; not generated.
 *
 * @param <T> the result type
 */
public final class Response<T> {
    private final int status;
    private final Map<String, List<String>> headers;
    private final T data;

    Response(int status, Map<String, List<String>> headers, T data) {
        this.status = status;
        Map<String, List<String>> h = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
        if (headers != null) {
            h.putAll(headers);
        }
        this.headers = Collections.unmodifiableMap(h);
        this.data = data;
    }

    /** The HTTP status, for example 201. */
    public int getStatus() {
        return status;
    }

    /** The response headers; names are matched without regard to case. */
    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    /** The first value of a header, or null. */
    public String getHeader(String name) {
        List<String> values = headers.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    /** The result, as the method without {@code WithResponse} returns it. */
    public T getData() {
        return data;
    }

    // scripts/idempotency-docs.mjs rewrites the Idempotency-Key sentence of the Javadoc below on
    // every generation; change its words there, not here.
    /**
     * Whether the API answered with the stored result of an earlier request with the same
     * {@code Idempotency-Key} (its {@code Idempotent-Replayed: true} header): nothing new was created.
     * No operation of the API takes that header yet, so today this is always false.
     */
    public boolean isIdempotentReplayed() {
        return "true".equalsIgnoreCase(getHeader(RetryInterceptor.IDEMPOTENT_REPLAYED));
    }
}
