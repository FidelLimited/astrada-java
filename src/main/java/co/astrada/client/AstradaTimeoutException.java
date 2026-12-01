package co.astrada.client;

/** No response in time: a connect, read or write timeout. {@link #getCause()} has the network error. {@link #getStatus()} is 0. Hand-written; not generated. */
public class AstradaTimeoutException extends AstradaConnectionException {
    private static final long serialVersionUID = 1L;

    public AstradaTimeoutException(Throwable cause) {
        super(cause);
    }
}
