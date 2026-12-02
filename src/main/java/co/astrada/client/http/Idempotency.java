package co.astrada.client.http;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

// scripts/idempotency-docs.mjs rewrites the Idempotency-Key sentence of the Javadoc below on
// every generation; change its words there, not here.
/**
 * Idempotency keys for creates. Hand-written; not generated. A create whose operation declares the
 * {@code Idempotency-Key} header sends the caller's key, or a new random one, and the client
 * layer marks that request as declared ({@link #declared}); {@link RetryInterceptor} retries a
 * POST or PATCH only when it carries a key <em>and</em> that mark. A key added by hand to another
 * call (through the 2.x API classes, or an interceptor of your own) does not make it retried: the
 * API honours the key only on operations that declare it. No operation of the API declares the
 * header yet, so no request is marked and every POST and PATCH is sent once; this is here for when
 * the API declares it.
 */
public final class Idempotency {
    /** The request tag type that marks a request whose operation declares {@code Idempotency-Key}. */
    public static final class Declared {
        static final Declared INSTANCE = new Declared();

        private Declared() {}
    }

    private static final ThreadLocal<Boolean> DECLARING = new ThreadLocal<>();

    private Idempotency() {}

    /** {@code key}, or a new random key (a UUID) when it is null or blank. */
    public static String keyOr(String key) {
        return key == null || key.trim().isEmpty() ? newKey() : key;
    }

    /** A new random key. */
    public static String newKey() {
        return UUID.randomUUID().toString();
    }

    /**
     * Runs a call of an operation that declares {@code Idempotency-Key}: the requests it builds on
     * this thread, while {@code call} runs, are marked {@link Declared}, so they may be retried
     * under their key. The client layer does this for every such create, and its calls build and
     * send on the calling thread.
     *
     * <p>The mark is read when the request is built, on the thread that runs {@code call}. A
     * request built on another thread (for example from a callback-style {@code *Async} method of
     * the 2.x classes, or an executor you hand the call to) is not marked: it is sent once and not
     * retried, which is the safe side. The mark then travels with the request (as an OkHttp tag),
     * so sending it later or from another thread keeps it.
     */
    public static <T> T declared(Supplier<T> call) {
        Objects.requireNonNull(call, "call");
        Boolean before = DECLARING.get();
        DECLARING.set(Boolean.TRUE);
        try {
            return call.get();
        } finally {
            if (before == null) {
                DECLARING.remove();
            } else {
                DECLARING.set(before);
            }
        }
    }

    /** Same as {@link #declared(Supplier)} for a call that returns nothing. */
    public static void declared(Runnable call) {
        Objects.requireNonNull(call, "call");
        declared(() -> {
            call.run();
            return null;
        });
    }

    /** The tag for a request built now on this thread, or null when no declared call is running. */
    public static Declared tagForRequestBeingBuilt() {
        return Boolean.TRUE.equals(DECLARING.get()) ? Declared.INSTANCE : null;
    }
}
