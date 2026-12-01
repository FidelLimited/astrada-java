package co.astrada.client.readme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The README's shape (SHIP-7763 docs overhaul decision, 2026-12-01): the "Upgrading from N.x" sections come after every usage
 * section and just before the reference tail (the client method and endpoint tables, the model list
 * and the licence), and no prose paragraph or list item runs over 80 words, so long text is split
 * into short paragraphs, lists or tables.
 */
class ReadmeStructureTest {
    /** The reference sections at the end of the README, in order. */
    private static final List<String> TAIL = Arrays.asList(
            "Client methods", "API endpoints (2.x classes, deprecated)", "Models", "Licence");

    /** Paragraphs allowed over the limit, by their first words, with the reason. None today. */
    private static final Map<String, String> LONG_ALLOWED = Collections.emptyMap();

    private static final int MAX_WORDS = 80;

    private static List<String> lines() throws Exception {
        String text = new String(Files.readAllBytes(Paths.get(System.getProperty("basedir", "."), "README.md")),
                StandardCharsets.UTF_8);
        return Arrays.asList(text.split("\n", -1));
    }

    @Test
    void upgradingSectionsComeAfterEveryUsageSectionAndBeforeTheReferenceTail() throws Exception {
        List<String> headings = new ArrayList<>();
        boolean fence = false;
        for (String line : lines()) {
            if (line.startsWith("```")) {
                fence = !fence;
            } else if (!fence && line.startsWith("## ")) {
                headings.add(line.substring(3).trim());
            }
        }
        int firstUpgrading = headings.indexOf("Upgrading from 2.x");
        assertTrue(firstUpgrading > 0, "no Upgrading from 2.x section: " + headings);
        // The Upgrading sections, then exactly the tail.
        List<String> after = headings.subList(firstUpgrading, headings.size());
        List<String> expected = new ArrayList<>();
        for (String h : after) {
            if (!h.startsWith("Upgrading from ")) {
                break;
            }
            expected.add(h);
        }
        assertEquals(Arrays.asList("Upgrading from 2.x", "Upgrading from 1.x"), expected);
        List<String> tail = new ArrayList<>(expected);
        tail.addAll(TAIL);
        assertEquals(tail, after, "after the Upgrading sections come only the reference sections");
        for (String h : headings.subList(0, firstUpgrading)) {
            assertTrue(!h.startsWith("Upgrading from ") && !TAIL.contains(h), h + " is out of place");
        }
    }

    @Test
    void noProseParagraphOrListItemRunsOverEightyWords() throws Exception {
        List<String> tooLong = new ArrayList<>();
        StringBuilder block = new StringBuilder();
        boolean fence = false;
        int lineNo = 0;
        int start = 0;
        for (String line : lines()) {
            lineNo++;
            boolean newItem = line.matches("\\s*(- |\\d+\\. ).*");
            boolean structural = line.startsWith("#") || line.contains(" | ") || line.startsWith("|")
                    || line.startsWith("<!--") || line.startsWith("[![");
            if (line.startsWith("```") || line.trim().isEmpty() || newItem || structural) {
                check(block, start, tooLong);
                block.setLength(0);
                if (line.startsWith("```")) {
                    fence = !fence;
                }
                if (fence || line.startsWith("```") || line.trim().isEmpty() || structural) {
                    continue;
                }
            }
            if (fence) {
                continue;
            }
            if (block.length() == 0) {
                start = lineNo;
            }
            block.append(line.trim()).append(' ');
        }
        check(block, start, tooLong);
        assertEquals(List.of(), tooLong, "split these into shorter paragraphs, a list or a table");
    }

    private static void check(StringBuilder block, int start, List<String> tooLong) {
        String text = block.toString().trim();
        if (text.isEmpty()) {
            return;
        }
        int words = text.split("\\s+").length;
        boolean allowed = LONG_ALLOWED.keySet().stream().anyMatch(text.replaceFirst("^(- |\\d+\\. )", "")::startsWith);
        if (words > MAX_WORDS && !allowed) {
            tooLong.add("README.md:" + start + " (" + words + " words): " + text.substring(0, Math.min(80, text.length())));
        }
    }
}
