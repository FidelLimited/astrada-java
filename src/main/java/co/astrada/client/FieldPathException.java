package co.astrada.client;

import java.io.IOException;

/**
 * A response or webhook body that does not fit its model, naming the field: {@link #getPath()} is
 * the path from the top of the body, for example {@code _embedded.messages[0].dateTime}.
 * Hand-written; the generated models throw it while checking a body.
 */
public class FieldPathException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    private final String path;
    private final String reason;

    public FieldPathException(String path, String reason) {
        super(path + ": " + reason);
        this.path = path;
        this.reason = reason;
    }

    /** The field's path from the top of the body, for example {@code transactionOccurrenceDate}. */
    public String getPath() {
        return path;
    }

    /** What is wrong with the field. */
    public String getReason() {
        return reason;
    }

    /** A check of a nested value. */
    @FunctionalInterface
    public interface Check {
        void run() throws IOException;
    }

    /** Runs a nested check, adding {@code segment} to the front of the path of any failure. */
    public static void at(String segment, Check check) throws IOException {
        try {
            check.run();
        } catch (FieldPathException e) {
            String rest = e.getPath();
            throw new FieldPathException(rest.startsWith("[") ? segment + rest : segment + "." + rest, e.getReason());
        } catch (IllegalArgumentException e) {
            throw new FieldPathException(segment, e.getMessage());
        }
    }
}
