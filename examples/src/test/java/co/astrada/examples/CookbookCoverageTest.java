package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every recipe in src/main has a test class here, named after it. */
class CookbookCoverageTest {
    private static List<String> names(Path dir, String suffix) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.matches("Recipe[0-9].*") && n.endsWith(suffix))
                    .map(n -> n.substring(0, n.length() - suffix.length()))
                    .sorted().collect(Collectors.toList());
        }
    }

    @Test
    void everyRecipeHasATestClass() throws IOException {
        Path base = Paths.get("src");
        List<String> recipes = names(base.resolve("main/java/co/astrada/examples"), ".java");
        List<String> tested = names(base.resolve("test/java/co/astrada/examples"), "Test.java");
        assertTrue(recipes.size() >= 8, "the eight recipes are there");
        assertEquals(recipes, tested, "a recipe without a test, or a test without a recipe");
    }
}
