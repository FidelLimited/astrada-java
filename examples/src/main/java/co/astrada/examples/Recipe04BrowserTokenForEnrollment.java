/*
 * Recipe 4: give the browser enrollment SDK a token for one signed-in user's subaccount.
 *
 * The Unified Enrollment SDK v2 in your page asks your backend for a token (its getAccessToken
 * option). This is that backend route. It:
 * - answers only a signed-in user, and only for a subaccount that user owns in your database;
 * - mints a new token each time with your SDK client: the separate client id and secret Astrada
 *   gives you for the browser. Never hand the browser a token of your backend API client: that
 *   token carries every scope your backend holds, writes included;
 * - refuses to return a token that carries a scope outside ALLOWED_SCOPES;
 * - answers the token as plain text, with Cache-Control: no-store.
 *
 * Know what the token can do: it is not tied to one subaccount. For its few minutes it works on
 * every subaccount of your account, within the SDK client's scopes. The check that the user owns
 * the subaccount happens here, on your server, and a user who copies the token can call the API
 * with it until it expires. When one subaccount must be the limit, send an enrollment link
 * instead (client.enrollmentLinks().create), which opens one subaccount only.
 *
 * Your page (not run here):
 *
 *   UnifiedEnrollmentSdk.open({
 *     subaccountId,                 // the same id the page sends below
 *     companyName: 'Northwind Travel',
 *     getAccessToken: async () => {
 *       const response = await fetch('/your-backend/astrada-sdk-token?subaccountId=' + encodeURIComponent(subaccountId));
 *       if (!response.ok) throw new Error('the token route answered ' + response.status);
 *       return response.text();
 *     },
 *     persona: 'cardholder',
 *   });
 *
 * Scopes: the SDK client needs the browser's scopes only (ALLOWED_SCOPES below). The backend
 * client needs none for this route.
 * Environment: sandbox or production. Self sign-up sandbox accounts have one client for both
 * uses, so there leave ALLOWED_SCOPES out (see allowedScopesFor below); never in production.
 *
 * Run it:  java co.astrada.examples.Recipe04BrowserTokenForEnrollment
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET (your backend client),
 *          ASTRADA_SDK_CLIENT_ID, ASTRADA_SDK_CLIENT_SECRET (your SDK client),
 *          ASTRADA_ENVIRONMENT (sandbox or production, default sandbox), PORT (default 3000),
 *          and ASTRADA_SELF_SIGNUP_SANDBOX=true only on a self sign-up sandbox account.
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.oauth.UnexpectedScopesException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Recipe04BrowserTokenForEnrollment {
    private Recipe04BrowserTokenForEnrollment() {}

    // cookbook:start inputs
    /**
     * The scopes the browser calls need: card enrollment and bank sign-in. Drop the two banking scopes
     * if you do not offer bank sign-in, and ask Astrada to remove any scope your SDK client holds
     * beyond this list. Never banking:admin or webhooks:write.
     */
    public static final List<String> ALLOWED_SCOPES = Collections.unmodifiableList(Arrays.asList(
            "subaccounts:read",
            "card-subscriptions:read",
            "card-subscriptions:create",
            "card-subscriptions:write", // only until Astrada has switched your SDK client to :create
            "card-verifications:read",
            "card-verifications:write",
            "enrollment-methods:write",
            "network-bulk-enrollments:write",
            "banking:read",
            "banking:write"));

    /** Your login and your table of who owns which subaccount. */
    public interface Sessions {
        /** The signed-in user of this request, or null. */
        String userOf(HttpExchange exchange);

        /** True when your database says this user may use this subaccount. */
        boolean owns(String userId, String subaccountId);
    }

    /** The SDK client's credentials, and the scopes its token may carry (null: not checked). */
    public static final class SdkClient {
        public final String clientId;
        public final String clientSecret;
        public final List<String> allowedScopes;

        public SdkClient(String clientId, String clientSecret, List<String> allowedScopes) {
            this.clientId = clientId;
            this.clientSecret = clientSecret;
            this.allowedScopes = allowedScopes;
        }
    }

    // cookbook:end inputs
    // cookbook:start token-route
    /** The token route, {@code GET /your-backend/astrada-sdk-token?subaccountId=...}. */
    public static HttpHandler sdkTokenRoute(ApiClient client, SdkClient sdkClient, Sessions sessions) {
        return exchange -> {
            if (!"GET".equals(exchange.getRequestMethod())
                    || !"/your-backend/astrada-sdk-token".equals(exchange.getRequestURI().getPath())) {
                answer(exchange, 404, null);
                return;
            }
            try {
                String userId = sessions.userOf(exchange);
                if (userId == null) {
                    answer(exchange, 401, null);
                    return;
                }
                String subaccountId = queryParameter(exchange.getRequestURI().getRawQuery(), "subaccountId");
                if (subaccountId == null || subaccountId.isEmpty() || !sessions.owns(userId, subaccountId)) {
                    answer(exchange, 403, null);
                    return;
                }
                // A new token on every call: the browser SDK asks again after a 401, and a cached token
                // would be the one Astrada just refused.
                String token = client.mintSdkAccessToken(sdkClient.clientId, sdkClient.clientSecret, sdkClient.allowedScopes);
                answer(exchange, 200, token);
            } catch (UnexpectedScopesException e) {
                // The SDK client holds a scope the browser must not get. Nothing was handed out.
                System.err.println("SDK client has extra scopes; ask Astrada to remove them: " + e.getExtraScopes());
                answerUnlessSent(exchange, 502);
            } catch (IOException | RuntimeException e) {
                System.err.println("could not mint the SDK token: " + e.getClass().getSimpleName() + " " + e.getMessage());
                answerUnlessSent(exchange, 502);
            }
        };
    }

    /**
     * Answers {@code status}, unless an answer has already started (writing the token failed, for
     * example because the browser went away): a second answer would fail too, so just close.
     */
    private static void answerUnlessSent(HttpExchange exchange, int status) throws IOException {
        if (exchange.getResponseCode() == -1) {
            answer(exchange, status, null);
        } else {
            exchange.close();
        }
    }

    private static void answer(HttpExchange exchange, int status, String text) throws IOException {
        if (text == null) {
            exchange.sendResponseHeaders(status, -1);
        } else {
            byte[] data = text.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(status, data.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(data);
            }
        }
        exchange.close();
    }

    private static String queryParameter(String rawQuery, String name) {
        if (rawQuery == null) {
            return null;
        }
        int start = 0;
        while (start <= rawQuery.length()) {
            int amp = rawQuery.indexOf('&', start);
            int end = amp < 0 ? rawQuery.length() : amp;
            String pair = rawQuery.substring(start, end);
            start = end + 1;
            int equals = pair.indexOf('=');
            if (equals > 0 && name.equals(URLDecoder.decode(pair.substring(0, equals), StandardCharsets.UTF_8))) {
                return URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }
    // cookbook:end token-route

    // cookbook:start scopes-for-environment
    /** The scopes to check: all of ALLOWED_SCOPES, except on a self sign-up sandbox account. */
    public static List<String> allowedScopesFor(String environment, boolean selfSignUpSandbox) {
        if ("sandbox".equals(environment) && selfSignUpSandbox) {
            return null;
        }
        return ALLOWED_SCOPES;
    }
    // cookbook:end scopes-for-environment

    /**
     * Replace with your own login and ownership table. Until you do, this refuses everyone, so the
     * route never hands a token to an anonymous caller.
     */
    static final class NobodySessions implements Sessions {
        @Override
        public String userOf(HttpExchange exchange) {
            return null;
        }

        @Override
        public boolean owns(String userId, String subaccountId) {
            return false;
        }
    }

    static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Set " + name);
        }
        return value;
    }

    public static void main(String[] args) throws IOException {
        String environment = System.getenv().getOrDefault("ASTRADA_ENVIRONMENT", "sandbox");
        if (!environment.equals("sandbox") && !environment.equals("production")) {
            throw new IllegalStateException("ASTRADA_ENVIRONMENT must be sandbox or production");
        }
        ApiClient client = Astrada.builder()
                .environment(environment.equals("sandbox") ? Environment.SANDBOX : Environment.PRODUCTION)
                .credentials(requireEnv("ASTRADA_ACCOUNT_ID"), requireEnv("ASTRADA_CLIENT_ID"), requireEnv("ASTRADA_CLIENT_SECRET"))
                .build();
        SdkClient sdkClient = new SdkClient(requireEnv("ASTRADA_SDK_CLIENT_ID"), requireEnv("ASTRADA_SDK_CLIENT_SECRET"),
                allowedScopesFor(environment, "true".equals(System.getenv("ASTRADA_SELF_SIGNUP_SANDBOX"))));
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "3000"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", sdkTokenRoute(client, sdkClient, new NobodySessions()));
        server.start();
        System.out.println("Token route on http://localhost:" + port + "/your-backend/astrada-sdk-token");
    }
}
