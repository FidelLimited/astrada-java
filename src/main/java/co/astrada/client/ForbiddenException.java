package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 403: the credentials may not make this call. Hand-written; not generated. */
public class ForbiddenException extends ApiException {
    private static final long serialVersionUID = 1L;

    public ForbiddenException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
