package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 400: the request is not valid; {@link #getItems()} names each field. Hand-written; not generated. */
public class BadRequestException extends ApiException {
    private static final long serialVersionUID = 1L;

    public BadRequestException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
