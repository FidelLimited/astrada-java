package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 409: the request conflicts with the resource's state. Hand-written; not generated. */
public class ConflictException extends ApiException {
    private static final long serialVersionUID = 1L;

    public ConflictException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
