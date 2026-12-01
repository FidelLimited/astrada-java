package co.astrada.client.http;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The {@code x-correlation-id} header every call sends: a new UUID per call, the same on that
 * call's retries and on its resend after a 401. Astrada's services log it with each request, so a
 * support question that quotes it (or the request id, {@code AstradaException.getRequestId()})
 * finds the call. Hand-written; not generated.
 *
 * <p>To send your own id (your trace id, for example), set {@code .correlationId(...)} on the
 * request builder, or wrap any call:
 * <pre>{@code
 * Subaccount s = CorrelationId.with("order-42", () -> client.subaccounts().get(id));
 * }</pre>
 */
public final class CorrelationId {
    /** The header name. */
    public static final String HEADER = "x-correlation-id";

    private static final ThreadLocal<String> NEXT = new ThreadLocal<>();

    private CorrelationId() {}

    /** The id for the call being built on this thread: the one set by {@link #with}, or a new UUID. */
    public static String next() {
        String id = NEXT.get();
        return id != null ? id : UUID.randomUUID().toString();
    }

    /**
     * Runs {@code call} with {@code correlationId} as the {@code x-correlation-id} of the calls it
     * makes on this thread (a null id means a new UUID per call, as usual).
     */
    public static <T> T with(String correlationId, Supplier<T> call) {
        Objects.requireNonNull(call, "call");
        String before = NEXT.get();
        NEXT.set(correlationId == null || correlationId.trim().isEmpty() ? null : correlationId);
        try {
            return call.get();
        } finally {
            if (before == null) {
                NEXT.remove();
            } else {
                NEXT.set(before);
            }
        }
    }

    /** Same as {@link #with(String, Supplier)} for a call that returns nothing. */
    public static void run(String correlationId, Runnable call) {
        Objects.requireNonNull(call, "call");
        with(correlationId, () -> {
            call.run();
            return null;
        });
    }
}
