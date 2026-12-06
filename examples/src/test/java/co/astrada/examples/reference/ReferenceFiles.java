package co.astrada.examples.reference;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The reference samples in src/main (one class per API operation), read by the tests here. */
final class ReferenceFiles {
    static final Path DIR = Paths.get("src", "main", "java", "co", "astrada", "examples", "reference");

    private ReferenceFiles() {}

    /** The class names, sorted. */
    static List<String> sampleNames() {
        if (!Files.isDirectory(DIR)) {
            throw new IllegalStateException("run the tests from examples/: " + DIR.toAbsolutePath() + " is missing");
        }
        try (Stream<Path> files = Files.list(DIR)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".java"))
                    .map(n -> n.substring(0, n.length() - ".java".length()))
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String read(String name) {
        try {
            return new String(Files.readAllBytes(DIR.resolve(name + ".java")), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
