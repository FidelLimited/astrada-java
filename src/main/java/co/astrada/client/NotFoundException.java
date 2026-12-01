package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 404: no such resource for this account. Hand-written; not generated. */
public class NotFoundException extends ApiException {
    private static final long serialVersionUID = 1L;

    public NotFoundException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
