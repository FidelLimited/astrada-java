package co.astrada.examples.reference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.testing.AstradaMock;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * One reference sample per API operation: docs.astrada.co's API reference shows the part of each
 * between {@code // region sample} and {@code // endregion sample} as the operation's Java SDK sample.
 *
 * <p>The operations are the ones in the API definition this SDK is built from (the public and
 * Banking API definitions with the sandbox-only operations, as the testing artifact ships it).
 * Every operation has exactly one class named after its operationId, except the ones in
 * {@link #NO_SAMPLE}; every class names an operation. ReferenceSamplesTest runs each one.
 */
class ReferenceCoverageTest {
    /** Operations with no sample, and why. */
    static final Map<String, String> NO_SAMPLE = Map.of(
            "Login", "the token route the testing artifact adds to its definition for the WireMock and Prism login;"
                    + " not an operation of the API reference, and the client logs in by itself");

    static final String START = "        // region sample";
    static final String END = "        // endregion sample";

    /** Every operationId in the API definition, sorted. */
    static TreeSet<String> operations() {
        try (InputStream in = AstradaMock.class.getClassLoader().getResourceAsStream(AstradaMock.DEFINITION)) {
            assertTrue(in != null, "the testing artifact has no " + AstradaMock.DEFINITION);
            JsonObject definition = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            TreeSet<String> ids = new TreeSet<>();
            for (Map.Entry<String, JsonElement> path : definition.getAsJsonObject("paths").entrySet()) {
                for (Map.Entry<String, JsonElement> operation : path.getValue().getAsJsonObject().entrySet()) {
                    JsonElement value = operation.getValue();
                    if (value.isJsonObject() && value.getAsJsonObject().has("operationId")) {
                        ids.add(value.getAsJsonObject().get("operationId").getAsString());
                    }
                }
            }
            return ids;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void everyOperationHasExactlyOneSampleAndEverySampleNamesAnOperation() {
        TreeSet<String> operations = operations();
        assertTrue(operations.size() > 60, "read " + operations.size() + " operations from the definition");
        for (String name : NO_SAMPLE.keySet()) {
            assertTrue(operations.contains(name), "NO_SAMPLE lists " + name + ", which is not an operation");
        }
        TreeSet<String> wanted = new TreeSet<>(operations);
        wanted.removeAll(NO_SAMPLE.keySet());
        TreeSet<String> samples = new TreeSet<>(ReferenceFiles.sampleNames());

        TreeSet<String> missing = new TreeSet<>(wanted);
        missing.removeAll(samples);
        TreeSet<String> unknown = new TreeSet<>(samples);
        unknown.removeAll(operations);
        TreeSet<String> listedAnyway = new TreeSet<>(samples);
        listedAnyway.retainAll(NO_SAMPLE.keySet());
        assertTrue(missing.isEmpty(), "operations without a sample: " + missing);
        assertTrue(unknown.isEmpty(), "samples that name no operation: " + unknown);
        assertTrue(listedAnyway.isEmpty(), "samples for operations NO_SAMPLE leaves out: " + listedAnyway);
        assertEquals(wanted, samples);
    }

    /** The shown part: a whole program a reader can copy. */
    @Test
    void everySampleRegionIsACompleteProgram() {
        Map<String, String> problems = new TreeMap<>();
        for (String name : ReferenceFiles.sampleNames()) {
            String source = ReferenceFiles.read(name);
            List<String> wrong = new ArrayList<>();
            int start = source.indexOf(START);
            int end = source.indexOf(END);
            if (start < 0 || end < start || source.indexOf(START, start + 1) >= 0 || source.indexOf(END, end + 1) >= 0) {
                problems.put(name, "needs one " + START + " line and one " + END + " line after it");
                continue;
            }
            String region = source.substring(start + START.length(), end);
            // The docs show only the body of main (Peter, 2026-12-06): the region opens right after
            // main's first line and closes right before its closing brace; the class, its imports
            // and main's signature sit outside it.
            if (!source.substring(0, start).stripTrailing().endsWith("public static void main(String[] args) {")) {
                wrong.add("the region does not open right after main's first line");
            }
            StringBuilder after = new StringBuilder();
            source.substring(end + END.length()).chars()
                .filter(c -> !Character.isWhitespace(c)).forEach(c -> after.append((char) c));
            if (!after.toString().equals("}}")) {
                wrong.add("code after the region (only main's and the class's closing braces may follow)");
            }
            if (!source.contains("public class " + name + " ")) {
                wrong.add("no public class " + name);
            }
            String[] needs = {
                "Astrada.builder()", ".environment(Environment.SANDBOX)",
                "System.getenv(\"ASTRADA_ACCOUNT_ID\")", "System.getenv(\"ASTRADA_CLIENT_ID\")",
                "System.getenv(\"ASTRADA_CLIENT_SECRET\")", "System.out.println(",
            };
            for (String need : needs) {
                if (!region.contains(need)) {
                    wrong.add("no " + need);
                }
            }
            // Content rules for the docs: no em dashes, and data read without regular expressions.
            String[] forbidden = {"\u2014", "java.util.regex", "Pattern.", ".matches(", ".replaceAll(", ".replaceFirst(", ".split("};
            for (String bad : forbidden) {
                if (source.contains(bad)) {
                    wrong.add("contains " + bad);
                }
            }
            if (!wrong.isEmpty()) {
                problems.put(name, String.join("; ", wrong));
            }
        }
        assertFalse(ReferenceFiles.sampleNames().isEmpty(), "no samples");
        assertTrue(problems.isEmpty(), "samples to fix: " + problems);
    }
}
