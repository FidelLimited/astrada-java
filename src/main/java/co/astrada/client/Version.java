package co.astrada.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** The SDK's version, from the build. Hand-written; not generated. */
public final class Version {
    /** This SDK's version, for example {@code 3.0.0}; {@code unknown} when the build did not record it. */
    public static final String SDK_VERSION = read();

    /** The User-Agent every request sends: {@code astrada-java/<version>}. */
    public static final String USER_AGENT = "astrada-java/" + SDK_VERSION;

    private Version() {}

    private static String read() {
        try (InputStream in = Version.class.getResourceAsStream("version.properties")) {
            if (in == null) {
                return "unknown";
            }
            Properties properties = new Properties();
            properties.load(in);
            String version = properties.getProperty("version", "").trim();
            return version.isEmpty() || version.startsWith("${") ? "unknown" : version;
        } catch (IOException e) {
            return "unknown";
        }
    }
}
