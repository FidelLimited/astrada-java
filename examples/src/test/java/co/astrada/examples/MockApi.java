package co.astrada.examples;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.request;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import co.astrada.client.ApiClient;
import co.astrada.client.testing.AstradaMock;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The astrada-java-testing WireMock stubs with a client on them, for the recipe tests. Answers a
 * test sets win over the shipped stubs (priority 10); `calls()` lists what the recipe sent, in order.
 */
final class MockApi implements AutoCloseable {
    static final Gson GSON = new Gson();
    /** The recorded real responses the SDK's own tests read (src/test/resources/recorded). */
    static final Path RECORDED = Paths.get("..", "src", "test", "resources", "recorded");

    final WireMockServer server;
    final ApiClient client;

    MockApi() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        AstradaMock.register(server);
        client = AstradaMock.client(server.baseUrl());
    }

    /** The body of a recorded response. */
    static JsonObject recorded(String name) {
        try {
            String text = new String(Files.readAllBytes(RECORDED.resolve(name)), StandardCharsets.UTF_8);
            return JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("body");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    /** Answers METHOD path (with this query parameter, when given) with status and body. */
    void answer(String method, String path, String queryName, String queryValue, int status, JsonElement body) {
        MappingBuilder mapping = request(method, urlPathEqualTo(path)).atPriority(queryName == null ? 3 : 2);
        if (queryName != null) {
            mapping = mapping.withQueryParam(queryName, equalTo(queryValue));
        }
        server.stubFor(mapping.willReturn(body == null
                ? aResponse().withStatus(status)
                : aResponse().withStatus(status).withHeader("Content-Type", "application/hal+json").withBody(GSON.toJson(body))));
    }

    void answer(String method, String path, int status, JsonElement body) {
        answer(method, path, null, null, status, body);
    }

    /** Every request, oldest first. */
    List<LoggedRequest> requests() {
        List<LoggedRequest> out = new ArrayList<>();
        for (ServeEvent event : server.getAllServeEvents()) {
            out.add(event.getRequest());
        }
        Collections.reverse(out);
        return out;
    }

    /** Every request as "login" or "METHOD /path", oldest first. */
    List<String> calls() {
        List<String> out = new ArrayList<>();
        for (LoggedRequest r : requests()) {
            String url = r.getUrl();
            int question = url.indexOf('?');
            String path = question < 0 ? url : url.substring(0, question);
            out.add(path.endsWith("/protocol/openid-connect/token") ? "login" : r.getMethod() + " " + path);
        }
        return out;
    }

    /** One query parameter of a request, or null. */
    static String query(LoggedRequest r, String name) {
        return r.queryParameter(name).isPresent() ? r.queryParameter(name).firstValue() : null;
    }

    /** The API requests, login left out, oldest first. */
    List<LoggedRequest> apiRequests() {
        List<LoggedRequest> out = new ArrayList<>();
        for (LoggedRequest r : requests()) {
            if (!r.getUrl().contains("/protocol/openid-connect/token")) {
                out.add(r);
            }
        }
        return out;
    }

    /** A HAL list page: {_embedded: {key: items}, _links: {self, next?}}. */
    static JsonObject page(String key, List<JsonObject> items, String next) {
        JsonObject embedded = new JsonObject();
        embedded.add(key, GSON.toJsonTree(items));
        JsonObject links = new JsonObject();
        links.add("self", json("{\"href\":\"/" + key + "\"}"));
        if (next != null) {
            JsonObject href = new JsonObject();
            href.addProperty("href", next);
            links.add("next", href);
        }
        JsonObject page = new JsonObject();
        page.add("_embedded", embedded);
        page.add("_links", links);
        return page;
    }

    @Override
    public void close() {
        server.stop();
    }
}
