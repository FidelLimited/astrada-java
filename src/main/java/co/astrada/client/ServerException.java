package co.astrada.client;

import java.util.List;
import java.util.Map;

/** A 5xx that remained after the SDK's retries (for calls it may retry). Hand-written; not generated. */
public class ServerException extends ApiException {
    private static final long serialVersionUID = 1L;

    public ServerException(String message, Throwable cause, int status, Map<String, List<String>> headers, String body) {
        super(message, cause, status, headers, body);
    }
}
