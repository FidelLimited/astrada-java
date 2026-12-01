package co.astrada.client;

import co.astrada.client.http.RetryInterceptor;
import co.astrada.client.model.ValidationProblemItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Type;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The base of every exception the SDK throws for a call: an error status from the API, a refused
 * login, a network failure or a response that cannot be read. Hand-written; not generated.
 *
 * <p>Catch a subclass for one case: {@link BadRequestException} (400),
 * {@link UnauthorizedException} (401), {@link ForbiddenException} (403),
 * {@link NotFoundException} (404), {@link ConflictException} (409),
 * {@link UnprocessableEntityException} (422), {@link RateLimitException} (429),
 * {@link ServerException} (5xx), {@link AstradaConnectionException} and
 * {@link AstradaTimeoutException} (no response). Unchecked.
 *
 * <pre>{@code
 * try {
 *     client.subaccounts().get(id);
 * } catch (NotFoundException e) {
 *     // e.getStatus() == 404
 * } catch (AstradaException e) {
 *     System.out.println(e.getStatus() + " " + e.getCode() + " " + e.getDetail());
 * }
 * }</pre>
 */
public class AstradaException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int status;
    private final Map<String, List<String>> responseHeaders;
    private final String responseBody;
    private volatile String correlationId;
    // Parsed on first use. volatile: another thread sees the parsed body or parses it again
    // itself (the result is the same), never a half-written field.
    private transient volatile JsonObject errorJson;
    private transient volatile boolean errorJsonParsed;

    protected AstradaException(String message, Throwable cause, int status, Map<String, List<String>> responseHeaders,
                               String responseBody) {
        super(message, cause);
        this.status = status;
        Map<String, List<String>> headers = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
        if (responseHeaders != null) {
            headers.putAll(responseHeaders);
        }
        this.responseHeaders = Collections.unmodifiableMap(headers);
        this.responseBody = responseBody;
    }

    /** The HTTP status, or 0 when no response arrived (see {@link #getCause()}). */
    public int getStatus() {
        return status;
    }

    /**
     * The error's machine-readable code, from the body's {@code code} or {@code errorCode} (for
     * example {@code RATE_LIMITED}); branch on this, not on the text. Null when the body has none.
     */
    public String getCode() {
        String code = stringField("code");
        return code != null ? code : stringField("errorCode");
    }

    /** The error's {@code title} (for example {@code Not Found}), or null. */
    public String getTitle() {
        return stringField("title");
    }

    /**
     * The error's {@code detail}, the text for people; for the Banking API's error body, its
     * {@code message}. Null when the body has neither.
     */
    public String getDetail() {
        String detail = stringField("detail");
        return detail != null ? detail : stringField("message");
    }

    /**
     * The validation items of a 400 or 422 (the body's {@code errors}, or {@code items}): each names
     * the field in {@code instance} and says what is wrong in {@code detail}. Empty when there are none.
     */
    public List<ValidationProblemItem> getItems() {
        JsonObject json = getErrorJson();
        JsonElement list = json == null ? null : json.has("errors") ? json.get("errors") : json.get("items");
        if (list == null || !list.isJsonArray()) {
            return Collections.emptyList();
        }
        List<ValidationProblemItem> items = new ArrayList<>();
        for (JsonElement item : (JsonArray) list) {
            if (!item.isJsonObject()) {
                continue;
            }
            try {
                items.add(JSON.getGson().fromJson(item, ValidationProblemItem.class));
            } catch (RuntimeException e) {
                // An item of another shape is left out here; getRaw() still has it.
            }
        }
        return Collections.unmodifiableList(items);
    }

    /**
     * The call's {@code x-correlation-id}: the id the SDK sent (a new UUID per call, or the one you
     * set). Quote it, with {@link #getRequestId()}, when you contact Astrada support.
     */
    public String getCorrelationId() {
        return correlationId;
    }

    /**
     * The API's id for this request (the {@code x-amzn-requestid} response header); null when no
     * response arrived. Quote it when you contact Astrada support.
     */
    public String getRequestId() {
        return getResponseHeader("x-amzn-requestid");
    }

    /** Sets the correlation id the call sent, if none is set yet; for the SDK. Returns this. */
    @SuppressWarnings("unchecked")
    public <E extends AstradaException> E withCorrelationId(String correlationId) {
        if (this.correlationId == null && correlationId != null) {
            this.correlationId = correlationId;
        }
        return (E) this;
    }

    /** The response body as text, exactly as it arrived; null when no response arrived. */
    public String getRaw() {
        return responseBody;
    }

    /**
     * The response body as text, as {@link #getRaw()} returns it (the 2.x name).
     *
     * @deprecated since 3.0; use {@link #getRaw()}. Removed in 4.0.
     */
    @Deprecated
    public String getResponseBody() {
        return getRaw();
    }

    /**
     * How long the API asked to wait before trying again ({@code Retry-After}, in seconds or as an
     * HTTP date), when the response had one.
     */
    public Optional<Duration> getRetryAfter() {
        Long millis = RetryInterceptor.retryAfterMillis(getResponseHeader("Retry-After"));
        return millis == null ? Optional.empty() : Optional.of(Duration.ofMillis(millis));
    }

    /** The response headers; header names are matched without regard to case. */
    public Map<String, List<String>> getResponseHeaders() {
        return responseHeaders;
    }

    /** The first value of a response header, or null. */
    public String getResponseHeader(String name) {
        List<String> values = responseHeaders.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    /** The response body as a JSON object, or null when it is empty or not a JSON object. */
    public JsonObject getErrorJson() {
        if (!errorJsonParsed) {
            JsonObject parsed;
            try {
                JsonElement element = responseBody == null ? null : JsonParser.parseString(responseBody);
                parsed = element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
            } catch (RuntimeException e) {
                parsed = null;
            }
            errorJson = parsed;
            errorJsonParsed = true; // written after errorJson, so a reader that sees true sees the body
        }
        return errorJson;
    }

    /**
     * The error body read as one of the error models, for example {@code ValidationProblem.class};
     * null when the body is missing or does not fit.
     */
    public <T> T getErrorBody(Class<T> type) {
        return getErrorBody((Type) type);
    }

    /** Same as {@link #getErrorBody(Class)}, for a generic type. */
    public <T> T getErrorBody(Type type) {
        if (getErrorJson() == null) {
            return null;
        }
        try {
            return JSON.getGson().fromJson(getErrorJson(), type);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String stringField(String name) {
        JsonObject json = getErrorJson();
        if (json == null || !json.has(name) || !json.get(name).isJsonPrimitive()) {
            return null;
        }
        return json.get(name).getAsString();
    }

    /**
     * What went wrong, ending with "Request id: <requestId> (correlation id <correlationId>)" so
     * a pasted log line is enough for support ("none" for an id that is not known).
     */
    @Override
    public String getMessage() {
        return withIds(baseMessage());
    }

    /** {@code text} followed by the request and correlation ids, when either is known. */
    protected String withIds(String text) {
        if (correlationId == null && getRequestId() == null) {
            return text;
        }
        String ids = "Request id: " + (getRequestId() != null ? getRequestId() : "none")
                + " (correlation id " + (correlationId != null ? correlationId : "none") + ")";
        if (text == null || text.isEmpty()) {
            return ids;
        }
        return text + (text.endsWith(".") ? " " : ". ") + ids;
    }

    /** The message without the ids. */
    protected String baseMessage() {
        if (status == 0) {
            return super.getMessage();
        }
        StringBuilder message = new StringBuilder("HTTP ").append(status);
        String title = getTitle();
        String detail = getDetail();
        String code = getCode();
        if (title != null) {
            message.append(' ').append(title);
        }
        if (detail != null) {
            message.append(": ").append(detail);
        }
        if (code != null) {
            message.append(" (").append(code).append(')');
        }
        if (title == null && detail == null && super.getMessage() != null) {
            message.append(": ").append(super.getMessage());
        }
        return message.toString();
    }
}
