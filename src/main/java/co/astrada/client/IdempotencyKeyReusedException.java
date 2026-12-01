package co.astrada.client;

import java.util.List;
import java.util.Map;

/**
 * A 422 with code {@code IDEMPOTENCY_KEY_REUSED}: the {@code Idempotency-Key} was already used
 * for a request with a different body. Never retried; send the new request with a new key.
 * Hand-written; not generated.
 */
public class IdempotencyKeyReusedException extends UnprocessableEntityException {
    private static final long serialVersionUID = 1L;

    /** The error code the API sends for it. */
    public static final String CODE = "IDEMPOTENCY_KEY_REUSED";

    public IdempotencyKeyReusedException(String message, Throwable cause, int status,
                                         Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
