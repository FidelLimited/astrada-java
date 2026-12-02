package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * C2, C14: the SDK's public names match vocabulary.json, the Java column of the naming table the
 * three SDKs share. Renaming a namespace, an error class or a getter without changing the table
 * fails here.
 */
class VocabularyTest {
    private static JsonObject vocabulary() throws Exception {
        return JsonParser.parseString(new String(Files.readAllBytes(Paths.get("vocabulary.json")),
                StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    private static void hasMethod(Class<?> type, String method, List<String> missing) {
        for (Method m : type.getMethods()) {
            if (m.getName().equals(method) && Modifier.isPublic(m.getModifiers())) {
                return;
            }
        }
        missing.add(type.getSimpleName() + "." + method);
    }

    @Test
    void namespacesAreExactlyTheTable() throws Exception {
        TreeSet<String> expected = new TreeSet<>();
        vocabulary().getAsJsonArray("namespaces").forEach(e -> expected.add(e.getAsString()));
        TreeSet<String> actual = new TreeSet<>();
        for (Method m : AstradaResources.class.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers()) && m.getParameterCount() == 0) {
                actual.add(m.getName());
            }
        }
        actual.add(ApiClient.class.getMethod("sandbox").getName());
        assertEquals(expected, actual);
    }

    @Test
    void errorsPagesWebhooksAndClientMatchTheTable() throws Exception {
        JsonObject v = vocabulary();
        List<String> missing = new ArrayList<>();

        JsonObject client = v.getAsJsonObject("client");
        Class<?> astrada = type(client.get("class").getAsString());
        hasMethod(astrada, client.get("builder").getAsString(), missing);
        Method build = astrada.getMethod("builder").getReturnType().getMethod(client.get("build").getAsString());
        assertEquals(client.get("returns").getAsString(), build.getReturnType().getName());

        JsonObject page = v.getAsJsonObject("page");
        Class<?> pageType = type(page.get("class").getAsString());
        for (String k : new String[] {"items", "hasMore", "nextCursor"}) {
            hasMethod(pageType, page.get(k).getAsString(), missing);
        }

        Class<?> base = type(v.get("baseError").getAsString());
        for (Map.Entry<String, JsonElement> e : v.getAsJsonObject("httpErrors").entrySet()) {
            assertTrue(base.isAssignableFrom(type(e.getValue().getAsString())), e.getValue().getAsString());
        }
        for (Map.Entry<String, JsonElement> e : v.getAsJsonObject("transportErrors").entrySet()) {
            assertTrue(base.isAssignableFrom(type(e.getValue().getAsString())), e.getValue().getAsString());
        }
        assertTrue(base.isAssignableFrom(type(v.get("idempotencyKeyReused").getAsString())));
        for (Map.Entry<String, JsonElement> e : v.getAsJsonObject("errorFields").entrySet()) {
            hasMethod(base, e.getValue().getAsString(), missing);
        }
        hasMethod(base, v.get("retryAfter").getAsString(), missing);
        hasMethod(type("co.astrada.client.resources.Response"), v.get("idempotentReplayed").getAsString(), missing);

        JsonObject hook = v.getAsJsonObject("webhookDispatch");
        hasMethod(type(hook.get("class").getAsString()), hook.get("method").getAsString(), missing);
        type(hook.get("eventTypes").getAsString());
        JsonObject signer = v.getAsJsonObject("testWebhookSigning");
        hasMethod(type(signer.get("class").getAsString()), signer.get("method").getAsString(), missing);

        JsonObject strict = v.getAsJsonObject("strict");
        hasMethod(Astrada.Builder.class, strict.get("client").getAsString().replace("Astrada.Builder.", ""), missing);
        hasMethod(type("co.astrada.client.webhooks.WebhookHandler"),
                strict.get("webhooks").getAsString().replace("WebhookHandler.", ""), missing);
        type(strict.get("error").getAsString());
        JsonObject corr = v.getAsJsonObject("correlation");
        hasMethod(base, corr.get("errorCorrelationId").getAsString(), missing);
        hasMethod(base, corr.get("errorRequestId").getAsString(), missing);
        hasMethod(type("co.astrada.client.resources.ListSubaccountsRequest$Builder"),
                corr.get("callerSupplied").getAsString(), missing);
        assertEquals(corr.get("header").getAsString(), co.astrada.client.http.CorrelationId.HEADER);
        assertTrue(Version.USER_AGENT.startsWith(v.get("userAgent").getAsString().replace("<version>", "")));
        // Every list namespace has listAll.
        for (Method ns : AstradaResources.class.getDeclaredMethods()) {
            Class<?> r = ns.getReturnType();
            boolean lists = false;
            for (Method m : r.getMethods()) {
                lists |= m.getName().equals("list");
            }
            if (lists) {
                hasMethod(r, v.get("allItems").getAsString(), missing);
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void unknownEnumValuesUseTheTableNames() throws Exception {
        JsonObject u = vocabulary().getAsJsonObject("unknownEnumValue");
        Class<?> status = type("co.astrada.client.model.Transaction$StatusEnum");
        status.getField(u.get("constant").getAsString());
        type("co.astrada.client.model.Transaction").getMethod(u.get("rawValue").getAsString().replace("<Field>", "Status"));
        type("co.astrada.client.model.SubaccountConfigurationVISABulkEnrollment")
                .getMethod(u.get("rawValues").getAsString().replace("<Field>", "BlockedCardTypes"));
    }

    // SDK 3.1: the enum types of the shared naming table (vocabulary.json `enums`, written from
    // api-spec's SDK enum table at generation) are the SDK's classes.
    @Test
    void enumTypesAreTheTablesClasses() throws Exception {
        List<String> missing = new ArrayList<>();
        int count = 0;
        for (JsonElement e : vocabulary().getAsJsonArray("enums")) {
            count++;
            try {
                Class<?> c = type(e.getAsString());
                if (!c.isEnum() && !c.getName().equals("co.astrada.client.webhooks.EventType")) {
                    missing.add(e.getAsString() + " (not an enum)");
                }
            } catch (ClassNotFoundException ex) {
                missing.add(e.getAsString());
            }
        }
        assertEquals(new ArrayList<String>(), missing);
        assertTrue(count > 60, "enums: " + count);
    }
}
