package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 429 that remained after the SDK's retries; {@link #getRetryAfter()} says how long to wait. Hand-written; not generated. */
public class RateLimitException extends ApiException {
    private static final long serialVersionUID = 1L;

    public RateLimitException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
