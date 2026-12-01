package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 401 that remained after the SDK logged in again once, or a refused login. Hand-written; not generated. */
public class UnauthorizedException extends ApiException {
    private static final long serialVersionUID = 1L;

    public UnauthorizedException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
