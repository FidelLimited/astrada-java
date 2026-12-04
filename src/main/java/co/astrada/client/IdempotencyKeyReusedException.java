package co.astrada.client;

import java.util.List;
import java.util.Map;

// scripts/idempotency-docs.mjs rewrites the Idempotency-Key sentence of the Javadoc below on
// every generation; change its words there, not here.
/**
 * A 422 with code {@code IDEMPOTENCY_KEY_REUSED}: the {@code Idempotency-Key} was already used
 * for a request with a different body. Never retried; send the new request with a new key.
 * Hand-written; not generated.
 * <p>These operations take the {@code Idempotency-Key} header: {@code client.subaccounts().create},
 * {@code client.enrollmentLinks().create}, {@code client.enrollmentLinks().createTeamLink},
 * {@code client.networkBulkEnrollments().create},
 * {@code client.networkBulkEnrollments().createConfirmation},
 * {@code client.networkBulkFeeds().create} and {@code client.webhooks().create}. The SDK sends a
 * new random key on each call to one of them and the same key on every retry of that call; pass
 * your own with {@code .idempotencyKey(...)} on the call's request builder. For 24 hours, a request
 * repeated with the same key gets the first request's status and body, with the
 * {@code Idempotent-Replayed: true} header.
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
