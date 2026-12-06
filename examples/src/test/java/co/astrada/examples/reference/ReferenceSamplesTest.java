package co.astrada.examples.reference;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import co.astrada.client.testing.AstradaMock;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs every reference sample against the astrada-java-testing WireMock stubs.
 *
 * <p>A sample builds its client with {@code environment(Environment.SANDBOX)}, so it would call the
 * real sandbox over TLS. To run the code as shown, this test reads each sample's source, adds one
 * call, {@code .sandboxBaseUrl(<the mock>)}, right after {@code .environment(Environment.SANDBOX)},
 * compiles the result in memory and runs its {@code main}. Nothing else in the source changes. The
 * credentials come from the environment, as in the sample: examples/pom.xml gives surefire sample
 * values for the three variables.
 *
 * <p>Each sample must print something and send exactly the API calls of its own operation (the
 * stub named after its class), besides the login.
 */
class ReferenceSamplesTest {
    static final String SET_UP = ".environment(Environment.SANDBOX)";
    static final String PACKAGE = ReferenceSamplesTest.class.getPackage().getName();

    static WireMockServer server;
    static Map<String, byte[]> compiled;

    @BeforeAll
    static void compileAgainstTheMock() {
        for (String name : new String[] {"ASTRADA_ACCOUNT_ID", "ASTRADA_CLIENT_ID", "ASTRADA_CLIENT_SECRET"}) {
            String value = System.getenv(name);
            assertTrue(value != null && !value.isEmpty(), "Set " + name + " (examples/pom.xml gives surefire a sample value)");
        }
        server = new WireMockServer(options().dynamicPort());
        server.start();
        AstradaMock.register(server);
        compiled = compile(server.baseUrl());
    }

    @AfterAll
    static void stop() {
        if (server != null) {
            server.stop();
        }
    }

    @TestFactory
    List<DynamicTest> everySampleRunsAgainstTheMock() {
        List<String> names = ReferenceFiles.sampleNames();
        assertFalse(names.isEmpty(), "no reference samples found");
        List<DynamicTest> tests = new ArrayList<>();
        for (String name : names) {
            tests.add(DynamicTest.dynamicTest(name, () -> run(name)));
        }
        return tests;
    }

    static void run(String name) throws Exception {
        server.resetRequests();
        String printed = runMain(name);
        assertFalse(printed.trim().isEmpty(), name + " printed nothing");

        List<String> calls = new ArrayList<>();
        for (ServeEvent event : server.getAllServeEvents()) {
            if (!event.getWasMatched()) {
                fail(name + " sent a request no stub answers: " + event.getRequest().getMethod() + " "
                        + event.getRequest().getUrl());
            }
            String stub = event.getStubMapping().getName();
            if (!"login".equals(stub)) {
                calls.add(stub);
            }
        }
        assertFalse(calls.isEmpty(), name + " made no API call");
        for (String call : calls) {
            assertEquals(name, call, name + " called another operation");
        }
    }

    /** Runs the in-memory class's main and returns what it printed. */
    static String runMain(String name) throws Exception {
        ClassLoader loader = new MemoryLoader(compiled, ReferenceSamplesTest.class.getClassLoader());
        Class<?> sample = loader.loadClass(PACKAGE + "." + name);
        Method main = sample.getMethod("main", String[].class);
        PrintStream original = System.out;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out, true, "UTF-8"));
        try {
            main.invoke(null, (Object) new String[0]);
        } catch (InvocationTargetException e) {
            throw new AssertionError(name + " threw " + e.getCause(), e.getCause());
        } finally {
            System.setOut(original);
        }
        String printed = new String(out.toByteArray(), StandardCharsets.UTF_8);
        original.print(printed);
        return printed;
    }

    /** Every sample's source with the mock as its sandbox base URL, compiled in memory: class name to bytes. */
    static Map<String, byte[]> compile(String baseUrl) {
        List<JavaFileObject> sources = new ArrayList<>();
        for (String name : ReferenceFiles.sampleNames()) {
            String source = ReferenceFiles.read(name);
            int at = source.indexOf(SET_UP);
            assertTrue(at >= 0 && source.indexOf(SET_UP, at + 1) < 0, name + " must call " + SET_UP + " exactly once");
            String pointed = source.substring(0, at + SET_UP.length()) + ".sandboxBaseUrl(\"" + baseUrl + "\")"
                    + source.substring(at + SET_UP.length());
            sources.add(new Source(PACKAGE.replace('.', '/') + "/" + name + ".java", pointed));
        }

        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertTrue(javac != null, "the tests need a JDK (javax.tools), not a JRE");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Map<String, ByteArrayOutputStream> classes = new HashMap<>();
        StandardJavaFileManager standard = javac.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
        String classPath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        try (Memory files = new Memory(standard, classes)) {
            boolean ok = javac.getTask(null, files, diagnostics,
                    List.of("-classpath", classPath, "-proc:none", "-Xlint:all,-serial,-processing", "-Werror"),
                    null, sources).call();
            if (!ok) {
                fail("the samples do not compile against the mock:\n" + diagnostics.getDiagnostics().stream()
                        .map(Diagnostic::toString).collect(Collectors.joining("\n")));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, byte[]> bytes = new HashMap<>();
        classes.forEach((name, out) -> bytes.put(name, out.toByteArray()));
        return bytes;
    }

    static final class Source extends SimpleJavaFileObject {
        private final String text;

        Source(String path, String text) {
            super(URI.create("string:///" + path), Kind.SOURCE);
            this.text = text;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return text;
        }
    }

    /** Keeps the compiled classes in memory. */
    static final class Memory extends ForwardingJavaFileManager<StandardJavaFileManager> {
        private final Map<String, ByteArrayOutputStream> classes;

        Memory(StandardJavaFileManager standard, Map<String, ByteArrayOutputStream> classes) {
            super(standard);
            this.classes = classes;
        }

        @Override
        public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind,
                FileObject sibling) {
            return new SimpleJavaFileObject(URI.create("mem:///" + className.replace('.', '/') + kind.extension), kind) {
                @Override
                public OutputStream openOutputStream() {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    classes.put(className, out);
                    return out;
                }
            };
        }
    }

    /** Loads the in-memory classes first, so they win over the copies Maven compiled. */
    static final class MemoryLoader extends ClassLoader {
        private final Map<String, byte[]> classes;

        MemoryLoader(Map<String, byte[]> classes, ClassLoader parent) {
            super(parent);
            this.classes = classes;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    byte[] bytes = classes.get(name);
                    if (bytes == null) {
                        return super.loadClass(name, resolve);
                    }
                    loaded = defineClass(name, bytes, 0, bytes.length);
                }
                if (resolve) {
                    resolveClass(loaded);
                }
                return loaded;
            }
        }
    }
}
