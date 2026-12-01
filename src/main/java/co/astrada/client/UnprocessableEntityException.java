package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 422: the request is well formed but cannot be done; {@link #getItems()} names each field. Hand-written; not generated. */
public class UnprocessableEntityException extends ApiException {
    private static final long serialVersionUID = 1L;

    public UnprocessableEntityException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
