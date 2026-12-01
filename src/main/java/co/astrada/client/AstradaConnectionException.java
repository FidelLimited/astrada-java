package co.astrada.client;

/** No response: the connection failed or dropped. {@link #getCause()} has the network error. {@link #getStatus()} is 0. Hand-written; not generated. */
public class AstradaConnectionException extends ApiException {
    private static final long serialVersionUID = 1L;

    public AstradaConnectionException(Throwable cause) {
        super(cause);
    }
}
