package co.astrada.client.testing;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.AstradaException;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Every operation's required parameters are enforced before anything is sent. For each client
 * method in client-required-parameters.json (written with the client layer, from the same list of
 * operations and the API definition), each required parameter is dropped in turn: a request builder fails at
 * {@code build()}, and a method argument fails its null check, each naming the parameter. The
 * sandbox calls fail the generated check. WireMock must have received nothing, not even a login.
 */
class RequiredParametersTest {
    private WireMockServer server;
    private ApiClient client;

    @BeforeEach
    void start() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        AstradaMock.register(server);
        client = Astrada.builder().sandboxBaseUrl(server.baseUrl())
                .credentials("mock-account", "mock-client", "mock-secret").build();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private static JsonArray rows() throws Exception {
        try (InputStream in = RequiredParametersTest.class.getResourceAsStream("/client-required-parameters.json")) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonArray();
        }
    }

    private static Class<?> type(String javaType) throws ClassNotFoundException {
        if (javaType.startsWith("List<")) {
            return List.class;
        }
        switch (javaType) {
            case "UUID": return UUID.class;
            case "String": return String.class;
            case "Integer": return Integer.class;
            case "Boolean": return Boolean.class;
            case "LocalDate": return LocalDate.class;
            case "BigDecimal": return BigDecimal.class;
            default: return Class.forName("co.astrada.client.model." + javaType);
        }
    }

    /** A non-null value of {@code t}: the content does not matter, no call is sent. */
    private static Object sample(Class<?> t) throws Exception {
        if (t == UUID.class) return UUID.randomUUID();
        if (t == String.class) return "x";
        if (t == Integer.class) return 1;
        if (t == Boolean.class) return Boolean.TRUE;
        if (t == LocalDate.class) return LocalDate.of(2026, 1, 1);
        if (t == BigDecimal.class) return BigDecimal.ONE;
        if (t == List.class) return Arrays.asList("x");
        if (t == java.util.Set.class) return new LinkedHashSet<>(Arrays.asList("x"));
        try {
            return t.getConstructor().newInstance();
        } catch (NoSuchMethodException noDefault) {
            // A one-of-several-shapes body: build it from its first shape.
            for (Constructor<?> c : t.getConstructors()) {
                if (c.getParameterCount() == 1 && c.getParameterTypes()[0].getPackage() == t.getPackage()) {
                    return c.newInstance(sample(c.getParameterTypes()[0]));
                }
            }
            throw noDefault;
        }
    }

    private static String nullMessage(Throwable e) {
        Throwable t = e instanceof InvocationTargetException ? e.getCause() : e;
        if (!(t instanceof NullPointerException)) {
            throw new AssertionError("expected a NullPointerException naming the parameter, got " + t, t);
        }
        return t.getMessage();
    }

    @Test
    void everyRequiredParameterIsCheckedBeforeAnythingIsSent() throws Exception {
        int operations = 0;
        int parameters = 0;
        List<String> failures = new ArrayList<>();
        for (JsonElement e : rows()) {
            JsonObject row = e.getAsJsonObject();
            if (row.get("sandbox").getAsBoolean()) {
                continue; // theSandboxCallsCheckTheirParametersToo
            }
            operations++;
            String ns = row.get("namespace").getAsString();
            String method = row.get("method").getAsString();
            Object resource = ApiClient.class.getMethod(ns).invoke(client);
            Set<String> required = new LinkedHashSet<>();
            boolean bodyRequired = false;
            for (JsonElement p : row.getAsJsonArray("required")) {
                required.add(p.getAsJsonObject().get("name").getAsString());
                bodyRequired |= p.getAsJsonObject().get("in").getAsString().equals("body");
            }
            parameters += required.size();
            Set<String> seen = new LinkedHashSet<>();

            // The request builder: drop each required field in turn.
            if (!row.get("request").isJsonNull()) {
                Class<?> request = Class.forName("co.astrada.client.resources." + row.get("request").getAsString());
                for (JsonElement dropped : row.getAsJsonArray("required")) {
                    String name = dropped.getAsJsonObject().get("name").getAsString();
                    Object builder = request.getMethod("builder").invoke(null);
                    for (JsonElement p : row.getAsJsonArray("required")) {
                        JsonObject param = p.getAsJsonObject();
                        if (param.get("name").getAsString().equals(name)) {
                            continue;
                        }
                        Class<?> t = type(param.get("type").getAsString());
                        builder.getClass().getMethod(param.get("name").getAsString(), t).invoke(builder, sample(t));
                    }
                    try {
                        builder.getClass().getMethod("build").invoke(builder);
                        failures.add(row.get("request").getAsString() + " built without " + name);
                    } catch (InvocationTargetException ex) {
                        String message = nullMessage(ex);
                        if (!message.contains(name + " is required")) {
                            failures.add(row.get("request").getAsString() + ": " + message);
                        }
                        seen.add(name);
                    }
                }
                // A null request is refused too.
                Method call = resource.getClass().getMethod(method, request);
                try {
                    call.invoke(resource, new Object[] {null});
                    failures.add(ns + "()." + method + "(null request) was sent");
                } catch (InvocationTargetException ex) {
                    nullMessage(ex);
                }
            }

            // Every method that takes its arguments directly: null each required one in turn.
            for (Method m : resource.getClass().getMethods()) {
                if (!(m.getName().equals(method) || m.getName().equals(method + "WithResponse"))
                        || m.getDeclaringClass() == Object.class) {
                    continue;
                }
                Class<?>[] types = m.getParameterTypes();
                if (types.length == 0 || types[0].getSimpleName().endsWith("Request")) {
                    continue;
                }
                for (int i = 0; i < types.length; i++) {
                    boolean isBody = types[i].getPackage().getName().equals("co.astrada.client.model");
                    if (isBody && !bodyRequired) {
                        continue; // an optional body: null is allowed
                    }
                    Object[] args = new Object[types.length];
                    for (int j = 0; j < types.length; j++) {
                        args[j] = j == i ? null : sample(types[j]);
                    }
                    try {
                        m.invoke(resource, args);
                        failures.add(ns + "()." + m.getName() + " sent with argument " + i + " null");
                    } catch (InvocationTargetException ex) {
                        String message = nullMessage(ex);
                        String name = required.stream().filter(n -> message.endsWith(ns + "()." + method + ": " + n + " is required"))
                                .findFirst().orElse(null);
                        if (name == null) {
                            failures.add(ns + "()." + m.getName() + ": " + message);
                        } else {
                            seen.add(name);
                        }
                    }
                }
            }
            for (String name : required) {
                if (!seen.contains(name)) {
                    failures.add(ns + "()." + method + ": " + name + " is never checked");
                }
            }
        }
        assertEquals(List.of(), failures);
        assertEquals(0, server.getAllServeEvents().size(), "nothing may be sent, not even a login");
        System.out.println("required parameters: " + operations + " operations, " + parameters + " required parameters");
        assertEquals(61, operations);
        assertEquals(65, parameters);
    }

    /** The model field whose JSON name is {@code jsonName}. */
    private static java.lang.reflect.Field field(Class<?> model, String jsonName) {
        for (java.lang.reflect.Field f : model.getDeclaredFields()) {
            com.google.gson.annotations.SerializedName name = f.getAnnotation(com.google.gson.annotations.SerializedName.class);
            if (name != null && name.value().equals(jsonName)) {
                f.setAccessible(true);
                return f;
            }
        }
        throw new AssertionError(model.getSimpleName() + " has no field " + jsonName);
    }

    /** A value for a body field of type {@code t}. */
    private static Object fieldSample(Class<?> t) throws Exception {
        if (t.isEnum()) {
            return t.getEnumConstants()[0];
        }
        if (t == List.class) return new ArrayList<>();
        if (t == java.util.Map.class) return new java.util.HashMap<>();
        if (t == java.net.URI.class) return java.net.URI.create("https://example.com/hook");
        if (t == java.time.OffsetDateTime.class) return java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z");
        if (t == Object.class) return "x";
        if (t == Long.class) return 1L;
        if (t == Double.class) return 1.0;
        return sample(t);
    }

    /** A body of {@code shape} with every field in {@code fields} set, except {@code dropped}. */
    private static Object body(Class<?> shape, List<String> fields, String dropped) throws Exception {
        Object body = shape.getConstructor().newInstance();
        for (String name : fields) {
            if (!name.equals(dropped)) {
                java.lang.reflect.Field f = field(shape, name);
                f.set(body, fieldSample(f.getType()));
            }
        }
        return body;
    }

    @Test
    void everyRequiredBodyFieldIsCheckedBeforeAnythingIsSent() throws Exception {
        int operations = 0;
        int fields = 0;
        List<String> failures = new ArrayList<>();
        for (JsonElement e : rows()) {
            JsonObject row = e.getAsJsonObject();
            if (row.get("body").isJsonNull() || row.get("sandbox").getAsBoolean()) {
                continue;
            }
            JsonObject bodyInfo = row.getAsJsonObject("body");
            String ns = row.get("namespace").getAsString();
            String method = row.get("method").getAsString();
            String operationId = row.get("operationId").getAsString();
            Object resource = ApiClient.class.getMethod(ns).invoke(client);
            boolean counted = false;
            for (java.util.Map.Entry<String, JsonElement> shapeEntry : bodyInfo.getAsJsonObject("shapes").entrySet()) {
                Class<?> shape = Class.forName("co.astrada.client.model." + shapeEntry.getKey());
                List<String> required = new ArrayList<>();
                shapeEntry.getValue().getAsJsonArray().forEach(x -> required.add(x.getAsString()));
                if (required.isEmpty()) {
                    continue;
                }
                if (!counted) {
                    operations++;
                    counted = true;
                }
                // The method that takes this shape directly.
                Method call = null;
                for (Method m : resource.getClass().getMethods()) {
                    if (m.getName().equals(method) && Arrays.asList(m.getParameterTypes()).contains(shape)) {
                        call = m;
                    }
                }
                if (call == null) {
                    failures.add(ns + "()." + method + " takes no " + shape.getSimpleName());
                    continue;
                }
                // A whole body passes the check.
                co.astrada.client.RequiredFields.check(operationId, body(shape, required, null),
                        bodyInfo.get("discriminator").isJsonNull() ? null : bodyInfo.get("discriminator").getAsString());
                for (String dropped : required) {
                    fields++;
                    Class<?>[] types = call.getParameterTypes();
                    Object[] args = new Object[types.length];
                    for (int i = 0; i < types.length; i++) {
                        args[i] = types[i] == shape ? body(shape, required, dropped) : sample(types[i]);
                    }
                    try {
                        call.invoke(resource, args);
                        failures.add(operationId + " sent without body field " + dropped);
                    } catch (InvocationTargetException ex) {
                        String expected = operationId + ": body field \"" + dropped + "\" is required";
                        if (!(ex.getCause() instanceof IllegalArgumentException) || !expected.equals(ex.getCause().getMessage())) {
                            failures.add(expected + ", got " + ex.getCause());
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
        assertEquals(0, server.getAllServeEvents().size(), "nothing may be sent, not even a login");
        System.out.println("required body fields: " + fields + " over " + operations + " operations");
        assertEquals(41, fields);
    }

    // A check that fails before sending carries no request or correlation id; only a sent request's error does.
    @Test
    void localErrorsCarryNoRequestIds() throws Exception {
        IllegalArgumentException missing = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> client.webhooks().create(new co.astrada.client.model.WebhookCreateParams()));
        assertTrue(!missing.getMessage().contains("Request id"), missing.getMessage());
        NullPointerException nullId = org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> client.subaccounts().get(null));
        assertTrue(!nullId.getMessage().contains("Request id"), nullId.getMessage());
        AstradaException generated = org.junit.jupiter.api.Assertions.assertThrows(AstradaException.class,
                () -> client.sandbox().deleteSubaccount(null));
        assertTrue(!generated.getMessage().contains("Request id"), generated.getMessage());
        org.junit.jupiter.api.Assertions.assertNull(generated.getCorrelationId());
        ApiClient production = Astrada.builder().environment(co.astrada.client.Environment.PRODUCTION)
                .credentials("a", "b", "c").build();
        // SandboxOnlyException is raised before anything is sent too: no ids.
        co.astrada.client.sandbox.SandboxOnlyException refused = org.junit.jupiter.api.Assertions.assertThrows(
                co.astrada.client.sandbox.SandboxOnlyException.class,
                () -> production.sandbox().deleteSubaccount(UUID.randomUUID()));
        assertTrue(!refused.getMessage().contains("Request id"), refused.getMessage());
        org.junit.jupiter.api.Assertions.assertNull(refused.getCorrelationId());
        org.junit.jupiter.api.Assertions.assertNull(refused.getRequestId());
        assertEquals(0, server.getAllServeEvents().size());
    }

    @Test
    void theSandboxCallsCheckTheirParametersToo() throws Exception {
        int calls = 0;
        List<String> failures = new ArrayList<>();
        Object sandbox = client.sandbox();
        for (Method m : co.astrada.client.api.SandboxApi.class.getDeclaredMethods()) {
            String name = m.getName();
            if (!Modifier.isPublic(m.getModifiers()) || m.getParameterCount() == 0
                    || name.endsWith("WithHttpInfo") || name.endsWith("Async") || name.endsWith("Call")
                    || name.startsWith("get") || name.startsWith("set")) {
                continue;
            }
            calls++;
            try {
                m.invoke(sandbox, new Object[m.getParameterCount()]);
                failures.add(name + " was sent with null arguments");
            } catch (InvocationTargetException ex) {
                Throwable t = ex.getCause();
                if (!(t instanceof AstradaException) || !t.getMessage().contains("Missing the required parameter")) {
                    failures.add(name + ": " + t);
                }
            }
        }
        // Their bodies' required fields, dropped one at a time.
        int bodyFields = 0;
        for (Method m : co.astrada.client.api.SandboxApi.class.getDeclaredMethods()) {
            String name = m.getName();
            if (!Modifier.isPublic(m.getModifiers()) || name.endsWith("WithHttpInfo") || name.endsWith("Async")
                    || name.endsWith("Call") || name.startsWith("get") || name.startsWith("set")) {
                continue;
            }
            Class<?>[] types = m.getParameterTypes();
            for (int b = 0; b < types.length; b++) {
                if (!types[b].getPackage().getName().equals("co.astrada.client.model")) {
                    continue;
                }
                List<String> required = new ArrayList<>(co.astrada.client.RequiredFields.requiredOf(types[b]));
                for (String dropped : required) {
                    bodyFields++;
                    Object[] args = new Object[types.length];
                    for (int i = 0; i < types.length; i++) {
                        args[i] = i == b ? body(types[b], required, dropped) : sample(types[i]);
                    }
                    String expected = Character.toUpperCase(name.charAt(0)) + name.substring(1)
                            + ": body field \"" + dropped + "\" is required";
                    try {
                        m.invoke(sandbox, args);
                        failures.add(name + " sent without body field " + dropped);
                    } catch (InvocationTargetException ex) {
                        if (!(ex.getCause() instanceof IllegalArgumentException) || !expected.equals(ex.getCause().getMessage())) {
                            failures.add(expected + ", got " + ex.getCause());
                        }
                    }
                }
            }
        }
        System.out.println("sandbox: " + calls + " calls, " + bodyFields + " required body fields");
        // The same as the list's sandbox rows.
        int listedCalls = 0;
        int listedFields = 0;
        for (JsonElement e : rows()) {
            JsonObject row = e.getAsJsonObject();
            if (row.get("sandbox").getAsBoolean()) {
                listedCalls++;
                if (!row.get("body").isJsonNull()) {
                    for (java.util.Map.Entry<String, JsonElement> shape : row.getAsJsonObject("body").getAsJsonObject("shapes").entrySet()) {
                        listedFields += shape.getValue().getAsJsonArray().size();
                    }
                }
            }
        }
        assertEquals(listedCalls, calls);
        assertEquals(listedFields, bodyFields);
        assertEquals(List.of(), failures);
        assertTrue(calls >= 10, "sandbox calls checked: " + calls);
        assertEquals(0, server.getAllServeEvents().size(), "nothing may be sent");
    }
}
