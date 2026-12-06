package co.astrada.client.readme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.webhooks.WebhookTestSigner;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;

/**
 * The README's webhook samples, run as written (the doc snippet check only compiles them):
 * "Testing your webhook endpoint" signs a body and handles it, and the AstradaWebhooks class answers
 * each kind of delivery with the status its comments promise. Each block is taken from README.md,
 * compiled with the JDK's compiler against the test class path and run; the only change is the
 * webhook secret, which the samples read from ASTRADA_WEBHOOK_SECRET.
 *
 * <p>Also: the README says nothing about Idempotency-Key while no generated operation declares the
 * header, so the text comes back with the feature and not before; once some do, it names exactly
 * those (IdempotencyDocsTest).
 */
public class ReadmeSamplesTest {
    /** A stand-in secret built at run time, so no secret-shaped literal sits in the source. */
    public static final String SECRET = "whsec_" + java.util.Base64.getEncoder()
            .encodeToString("standin webhook secret, 32 bytes".getBytes(StandardCharsets.UTF_8));

    private static Path root() {
        return Paths.get(System.getProperty("basedir", ".")).toAbsolutePath();
    }

    private static String readme() throws Exception {
        return new String(Files.readAllBytes(root().resolve("README.md")), StandardCharsets.UTF_8);
    }

    /** The ```java block that holds {@code marker}, or else the first one after it. */
    private static String javaBlockAfter(String readme, String marker) {
        int at = readme.indexOf(marker);
        assertTrue(at >= 0, "README.md has no " + marker);
        int open = readme.lastIndexOf("```java\n", at);
        if (open >= 0 && readme.indexOf("```\n", open + 8) > at) {
            at = open;
        }
        Matcher m = Pattern.compile("```java\n(.*?)```", Pattern.DOTALL).matcher(readme);
        assertTrue(m.find(at), "no java block after " + marker);
        return m.group(1).replace("System.getenv(\"ASTRADA_WEBHOOK_SECRET\")",
                ReadmeSamplesTest.class.getName() + ".SECRET");
    }

    /** Compiles {@code sources} (class name -> text, package readmesample) and loads them. */
    private static ClassLoader compile(Map<String, String> sources) throws Exception {
        Path dir = Files.createTempDirectory("readme-samples");
        Path src = dir.resolve("src/readmesample");
        Path out = dir.resolve("classes");
        Files.createDirectories(src);
        Files.createDirectories(out);
        List<String> args = new ArrayList<>(Arrays.asList("-proc:none", "-nowarn", "-d", out.toString(),
                "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"))));
        for (Map.Entry<String, String> e : sources.entrySet()) {
            Path file = src.resolve(e.getKey() + ".java");
            Files.write(file, ("package readmesample;\n" + e.getValue()).getBytes(StandardCharsets.UTF_8));
            args.add(file.toString());
        }
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertNotNull(javac, "the tests need a JDK (javax.tools)");
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int status = javac.run(null, null, errors, args.toArray(new String[0]));
        assertEquals(0, status, "a README sample does not compile:\n" + errors);
        return new URLClassLoader(new URL[] {out.toUri().toURL()}, ReadmeSamplesTest.class.getClassLoader());
    }

    /** A README block of statements, as the body of a method that returns {@code result}. */
    private static String steps(String block, String result) {
        StringBuilder imports = new StringBuilder();
        StringBuilder body = new StringBuilder();
        for (String line : block.split("\n", -1)) {
            (line.startsWith("import ") ? imports : body).append(line).append('\n');
        }
        return imports + "public class Steps {\n  public static Object run() throws Exception {\n" + body
                + "    return " + result + ";\n  }\n}\n";
    }

    @Test
    void theWebhookTestSampleIsHandledByItsListener() throws Exception {
        String block = javaBlockAfter(readme(), "### Testing your webhook endpoint");
        ClassLoader loader = compile(Map.of("Steps", steps(block, "handled")));
        PrintStream before = System.out;
        ByteArrayOutputStream printed = new ByteArrayOutputStream();
        Object handled;
        synchronized (System.class) {
            System.setOut(new PrintStream(printed, true, "UTF-8"));
            try {
                handled = loader.loadClass("readmesample.Steps").getMethod("run").invoke(null);
            } finally {
                System.setOut(before);
            }
        }
        assertEquals(Boolean.TRUE, handled);
        // The listener prints the typed state (BANK_ACCOUNT_STATE_CHANGED_TYPED), as the sample's comment says.
        assertEquals("active", printed.toString("UTF-8").trim());
    }

    @Test
    void theWebhookEndpointSampleAnswersAsItsCommentsSay() throws Exception {
        String block = javaBlockAfter(readme(), "public class AstradaWebhooks");
        // The sample's store throws until it is replaced; KeepingWebhooks replaces it, as a user would.
        String keeping = "import java.util.*;\n"
                + "public class KeepingWebhooks extends AstradaWebhooks {\n"
                + "  public final List<List<String>> kept = new ArrayList<>();\n"
                + "  @Override int storeUnreadable(String rawBody, Map<String, String> headers, String reason) {\n"
                + "    kept.add(Arrays.asList(rawBody, headers.get(\"webhook-id\"), headers.get(\"webhook-event-type\"), reason));\n"
                + "    return (int) kept.stream().filter(k -> Objects.equals(k.get(1), headers.get(\"webhook-id\"))).count();\n"
                + "  }\n"
                + "}\n";
        ClassLoader loader = compile(Map.of("AstradaWebhooks", block, "KeepingWebhooks", keeping));
        Class<?> plainCls = loader.loadClass("readmesample.AstradaWebhooks");
        Constructor<?> plainCtor = plainCls.getDeclaredConstructor();
        plainCtor.setAccessible(true);
        Object notSetUp = plainCtor.newInstance();
        Class<?> cls = loader.loadClass("readmesample.KeepingWebhooks");
        Object endpoint = cls.getDeclaredConstructor().newInstance();
        Method handle = plainCls.getMethod("handle", String.class, Map.class);
        @SuppressWarnings("unchecked")
        List<List<String>> kept = (List<List<String>>) cls.getField("kept").get(endpoint);

        JsonObject transaction = recordedTransaction();
        String body = transaction.toString();
        java.util.logging.Logger log = java.util.logging.Logger.getLogger("readmesample.AstradaWebhooks");
        List<java.util.logging.LogRecord> logged = java.util.Collections.synchronizedList(new ArrayList<>());
        java.util.logging.Handler capture = new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) { logged.add(r); }
            @Override public void flush() {}
            @Override public void close() {}
        };
        log.addHandler(capture);
        PrintStream before = System.out;
        ByteArrayOutputStream printed = new ByteArrayOutputStream();
        synchronized (System.class) {
            System.setOut(new PrintStream(printed, true, "UTF-8"));
            try {
                // Signed and of its type: handled (the listener prints the transaction id).
                assertEquals(200, handle.invoke(endpoint, body, signed("transaction.created", body)));
                String id = transaction.get("id").getAsString();
                assertTrue(printed.toString("UTF-8").contains(id), printed.toString("UTF-8"));
                printed.reset();
                // A bad signature: refused.
                Map<String, String> forged = signed("transaction.created", body);
                forged.put("webhook-signature", "v1,AAAA");
                assertEquals(400, handle.invoke(endpoint, body, forged));

                // A body that does not have the shape of the header's type: logged at warning with the
                // webhook id, both types and the correlation id, answered 200, no listener called.
                Map<String, String> wrongShape = signed("bankaccount.state_changed", body);
                wrongShape.put("x-correlation-id", "corr-7\r\nFORGED log line");
                assertEquals(200, handle.invoke(endpoint, body, wrongShape));
                // A body eventType that differs from the header: the same.
                JsonObject typed = recordedTransaction();
                typed.addProperty("eventType", "transaction.updated");
                String typedBody = typed.toString();
                Map<String, String> otherType = signed("transaction.created", typedBody);
                assertEquals(200, handle.invoke(endpoint, typedBody, otherType));
                assertEquals("", printed.toString("UTF-8"), "a mismatched delivery must not reach a listener");
                // Both were kept first (Astrada does not send them again after the 200): body, id, type, reason.
                assertEquals(2, kept.size());
                assertEquals(Arrays.asList(body, wrongShape.get("webhook-id"), "bankaccount.state_changed"),
                        kept.get(0).subList(0, 3));
                assertTrue(kept.get(0).get(3).contains("shape of a bankaccount.state_changed"), kept.get(0).get(3));
                assertEquals(Arrays.asList(typedBody, otherType.get("webhook-id"), "transaction.created"),
                        kept.get(1).subList(0, 3));
                assertTrue(kept.get(1).get(3).contains("eventType is transaction.updated"), kept.get(1).get(3));
                // Not kept (the store is not set up): 500, so Astrada delivers it again; nothing logged.
                assertEquals(500, handle.invoke(notSetUp, body, signed("bankaccount.state_changed", body)));
                assertEquals(2, logged.size());
                java.util.logging.LogRecord shape = logged.get(0);
                assertEquals(java.util.logging.Level.WARNING, shape.getLevel());
                assertTrue(shape.getMessage().contains(wrongShape.get("webhook-id")), shape.getMessage());
                assertTrue(shape.getMessage().contains("header type bankaccount.state_changed"), shape.getMessage());
                assertTrue(shape.getMessage().contains("correlation id corr-7__FORGED log line"), shape.getMessage());
                assertFalse(shape.getMessage().contains("\r") || shape.getMessage().contains("\n"), shape.getMessage());
                assertTrue(shape.getMessage().contains("will not send this event again"), shape.getMessage());
                java.util.logging.LogRecord other = logged.get(1);
                assertTrue(other.getMessage().contains(otherType.get("webhook-id")), other.getMessage());
                assertTrue(other.getMessage().contains("header type transaction.created, body type transaction.updated"),
                        other.getMessage());

                // Signed but not JSON: kept and answered 200 (a retry cannot fix it); 500 when not kept.
                String notJson = "<html>not json</html>";
                Map<String, String> notJsonHeaders = signed("transaction.created", notJson);
                int keptBefore = kept.size();
                assertEquals(200, handle.invoke(endpoint, notJson, notJsonHeaders));
                assertEquals(keptBefore + 1, kept.size());
                assertEquals(notJson, kept.get(keptBefore).get(0));
                assertTrue(kept.get(keptBefore).get(3).contains("not JSON"), kept.get(keptBefore).get(3));
                assertEquals(500, handle.invoke(notSetUp, notJson, signed("transaction.created", notJson)));
                kept.remove(keptBefore);
                // Signed but unreadable: not kept by the sample's own store, so 500 (deliver again); kept by a
                // real store, still 500 until it has failed MAX_UNREADABLE_DELIVERIES times.
                transaction.getAsJsonObject("_embedded").getAsJsonObject("cardSubscription").add("cardId", new JsonObject());
                String unreadable = transaction.toString();
                assertEquals(500, handle.invoke(notSetUp, unreadable, signed("transaction.created", unreadable)));
                assertEquals(500, handle.invoke(endpoint, unreadable, signed("transaction.created", unreadable)));
                assertEquals(3, kept.size());
            } finally {
                System.setOut(before);
                log.removeHandler(capture);
            }
        }
    }

    @Test
    void theReadmeMentionsIdempotencyKeysOnlyWhenAnOperationDeclaresTheHeader() throws Exception {
        boolean declared;
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/co/astrada/client/resources"))) {
            declared = files.filter(p -> p.toString().endsWith("Resource.java")).anyMatch(p -> {
                try {
                    return new String(Files.readAllBytes(p), StandardCharsets.UTF_8).contains("Idempotency.declared(");
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        }
        List<String> mentions = Arrays.stream(readme().split("\n"))
                .filter(line -> line.toLowerCase(java.util.Locale.ROOT).contains("idempoten"))
                .collect(Collectors.toList());
        if (declared) {
            assertFalse(mentions.isEmpty(), "an operation declares Idempotency-Key: describe it in the README");
            // And the README names exactly those operations (the generation step writes it).
            assertEquals(co.astrada.client.IdempotencyDocsTest.declaredCalls(),
                    co.astrada.client.IdempotencyDocsTest.listed(readme(), "`"));
        } else {
            assertEquals(List.of(), mentions, "no operation declares Idempotency-Key, so the README must not offer it");
        }
    }

    private static Map<String, String> signed(String type, String body) {
        Map<String, String> headers = WebhookTestSigner.sign(SECRET, body);
        headers.put("webhook-event-type", type);
        return headers;
    }

    private static JsonObject recordedTransaction() throws Exception {
        try (InputStream in = ReadmeSamplesTest.class.getResourceAsStream("/recorded/GET_transactions_id.200.json")) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("body");
        }
    }
}
