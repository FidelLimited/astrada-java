package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

/**
 * The Javadoc and README text about Idempotency-Key against the client layer: while no generated
 * operation declares the header, each place says so; once some do, each place names exactly those
 * calls (the ones whose resource method marks its request with {@code Idempotency.declared}).
 * The SDK's generation step writes the text, and its own test holds each place to the exact words it
 * writes; this one checks only what the text claims against the layer, so the words live in one place.
 */
public class IdempotencyDocsTest {
    private static final String LIST_START = "These operations take the ";

    /** The hand-written files whose Javadoc says which operations take the header. */
    private static final List<String> PLACES = Arrays.asList(
            "src/main/java/co/astrada/client/resources/Response.java",
            "src/main/java/co/astrada/client/http/Idempotency.java",
            "src/main/java/co/astrada/client/http/RetryInterceptor.java",
            "src/main/java/co/astrada/client/IdempotencyKeyReusedException.java",
            "src/main/java/co/astrada/client/Astrada.java");

    /** What each place says while no operation declares the header (each in its own words). */
    private static final Pattern NONE = Pattern.compile("(?i)no operation of the API (takes|declares)");

    private static Path root() {
        return Paths.get(System.getProperty("basedir", ".")).toAbsolutePath();
    }

    private static String read(String file) {
        try {
            return new String(Files.readAllBytes(root().resolve(file)), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Javadoc and Markdown as one line: line breaks and the Javadoc's leading stars become spaces. */
    private static String flat(String text) {
        return text.replaceAll("\\s*\\n\\s*(\\*(?!/)\\s?)?", " ");
    }

    /**
     * The calls {@code client.<namespace>().<method>} whose resource method marks the request as
     * declaring Idempotency-Key, sorted.
     */
    public static List<String> declaredCalls() throws IOException {
        Pattern method = Pattern.compile("^    public (?!final |static )[\\w<>, ?.]+ (\\w+)\\([^)]*\\) \\{$", Pattern.MULTILINE);
        TreeSet<String> calls = new TreeSet<>();
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/co/astrada/client/resources"))) {
            for (Path p : files.filter(f -> f.toString().endsWith("Resource.java")).collect(Collectors.toList())) {
                String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                String cls = p.getFileName().toString().replace("Resource.java", "");
                String ns = Character.toLowerCase(cls.charAt(0)) + cls.substring(1);
                Matcher m = method.matcher(src);
                List<Integer> starts = new ArrayList<>();
                List<String> names = new ArrayList<>();
                while (m.find()) {
                    starts.add(m.start());
                    names.add(m.group(1));
                }
                for (int i = 0; i < names.size(); i++) {
                    int end = i + 1 < starts.size() ? starts.get(i + 1) : src.length();
                    if (src.substring(starts.get(i), end).contains("Idempotency.declared(")) {
                        calls.add("client." + ns + "()." + names.get(i).replaceFirst("WithResponse$", ""));
                    }
                }
            }
        }
        return new ArrayList<>(calls);
    }

    /**
     * The calls a text names after "These operations take the ... header:", sorted; empty when it
     * has no such list. The names follow in the sentence ({@code a}, {@code b} and {@code c}.) or
     * as a Markdown list, one {@code - } item each (the README). {@code quote} is how a name is
     * quoted: {@code "`"} or {@code "{@code "}.
     */
    public static List<String> listed(String text, String quote) {
        String flat = flat(text);
        int i = flat.indexOf(LIST_START);
        if (i < 0) {
            return Collections.emptyList();
        }
        int colon = flat.indexOf("header: ", i);
        assertTrue(colon >= 0, "\"" + LIST_START + "\" with no \"header: \" after it: " + excerpt(flat, i));
        String close = quote.equals("`") ? "`" : "}";
        String after = flat.substring(colon + "header: ".length());
        String names;
        if (after.startsWith("- ")) {
            Matcher items = Pattern.compile("(- " + Pattern.quote(quote) + "[^`}]+" + Pattern.quote(close) + " ?)+")
                    .matcher(after);
            assertTrue(items.lookingAt(), "the list after \"" + LIST_START + "\" has no item: " + excerpt(flat, i));
            names = items.group();
        } else {
            int end = flat.indexOf(". ", colon);
            assertTrue(end >= 0, "the list after \"" + LIST_START + "\" has no \". \" after it: " + excerpt(flat, i));
            names = flat.substring(colon + "header: ".length(), end);
        }
        Matcher m = Pattern.compile(Pattern.quote(quote) + "([^`}]+)" + Pattern.quote(close)).matcher(names);
        TreeSet<String> out = new TreeSet<>();
        while (m.find()) {
            out.add(m.group(1));
        }
        return new ArrayList<>(out);
    }

    /** Up to 80 characters of {@code text} from {@code from}, for a failure message. */
    private static String excerpt(String text, int from) {
        return text.substring(from, Math.min(text.length(), from + 80));
    }

    @Test
    void theJavadocNamesExactlyTheOperationsThatTakeTheHeader() throws Exception {
        List<String> declared = declaredCalls();
        for (String place : PLACES) {
            String flat = flat(read(place));
            if (declared.isEmpty()) {
                assertTrue(NONE.matcher(flat).find(), place + " must say no operation takes the header yet");
                assertFalse(flat.contains(LIST_START), place + " names operations, but none declares the header");
            } else {
                assertFalse(NONE.matcher(flat).find(), place + " still says no operation takes the header");
                assertEquals(declared, listed(flat, "{@code "), place + " must name the calls that take the header");
                assertTrue(flat.contains("{@code Idempotent-Replayed: true} header."), place);
            }
        }
    }

    @Test
    void aListWithoutItsColonOrEndFailsWithAReadableMessage() {
        AssertionFailedError noColon = assertThrows(AssertionFailedError.class,
                () -> listed("These operations take the {@code Idempotency-Key} header {@code a}.", "{@code "));
        assertTrue(noColon.getMessage().contains("with no \"header: \" after it"), noColon.getMessage());
        AssertionFailedError noEnd = assertThrows(AssertionFailedError.class,
                () -> listed("These operations take the {@code Idempotency-Key} header: {@code a}", "{@code "));
        assertTrue(noEnd.getMessage().contains("has no \". \" after it"), noEnd.getMessage());
        assertEquals(Arrays.asList("a", "b"),
                listed("These operations take the {@code Idempotency-Key} header: {@code b} and {@code a}. More.", "{@code "));
    }

    @Test
    void aMarkdownListEndsAtItsLastItem() {
        String readme = "These operations take the `Idempotency-Key` header:\n\n- `b`\n- `a`\n\nThe SDK sends `c`. More.";
        assertEquals(Arrays.asList("a", "b"), listed(readme, "`"));
        AssertionFailedError empty = assertThrows(AssertionFailedError.class,
                () -> listed("These operations take the `Idempotency-Key` header:\n\n- b\n", "`"));
        assertTrue(empty.getMessage().contains("has no item"), empty.getMessage());
    }

    @Test
    void theReadmeNamesExactlyTheOperationsThatTakeTheHeader() throws Exception {
        List<String> declared = declaredCalls();
        String readme = read("README.md");
        assertEquals(declared, listed(readme, "`"), "README.md \"Retries and timeouts\" must name the calls that take the header");
        if (!declared.isEmpty()) {
            assertTrue(flat(readme).contains("`Idempotent-Replayed: true` header"), "README.md must say what a replay returns");
        }
    }
}
