package co.astrada.client;

import java.io.IOException;

/**
 * Whether reading a body refuses a required field that is missing. Hand-written; not generated.
 *
 * <p>By default (lenient) a required field the body lacks reads as null, so an answer or a webhook
 * is never lost over one missing field. In strict mode ({@code Astrada.builder().strict(true)},
 * {@code WebhookHandler.strict(true)}) it throws {@link FieldPathException} naming the field.
 * The setting applies to the thread reading the body, for the length of that read.
 */
public final class Strictness {
    private static final ThreadLocal<Boolean> STRICT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private Strictness() {}

    /** Whether the body being read on this thread is read strictly. */
    public static boolean isStrict() {
        return STRICT.get();
    }

    /** A read that may throw. */
    @FunctionalInterface
    public interface Read<T> {
        T run() throws IOException;
    }

    /** Runs {@code read} in strict or lenient mode, then restores the mode this thread had. */
    public static <T> T with(boolean strict, Read<T> read) throws IOException {
        boolean before = STRICT.get();
        STRICT.set(strict);
        try {
            return read.run();
        } finally {
            STRICT.set(before);
        }
    }

    /** Same as {@link #with(boolean, Read)} for a read that does no I/O, so no checked exception. */
    public static <T> T read(boolean strict, java.util.function.Supplier<T> read) {
        boolean before = STRICT.get();
        STRICT.set(strict);
        try {
            return read.get();
        } finally {
            STRICT.set(before);
        }
    }

    /**
     * In strict mode, refuses a required date-time sent as an empty string, naming the field: strict
     * reading reports data that deviates from the definition. Lenient reading (the default) reads
     * {@code ""} as null and never throws. The generated models call this for each required
     * date-time field.
     */
    public static void refuseEmptyDateTime(com.google.gson.JsonElement body, String field) {
        if (!isStrict() || body == null || !body.isJsonObject()) {
            return;
        }
        com.google.gson.JsonElement value = body.getAsJsonObject().get(field);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                && value.getAsString().isEmpty()) {
            throw new FieldPathException(field, "a required date-time, but an empty string");
        }
    }

    /**
     * Runs a check strictly. The generated one-of-several-shapes models check each shape this way:
     * the required fields are what tells the shapes apart.
     */
    public static void strictly(FieldPathException.Check check) throws IOException {
        with(true, () -> {
            check.run();
            return null;
        });
    }
}
