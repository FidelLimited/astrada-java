import co.astrada.client.JSON;
import co.astrada.client.Version;
import co.astrada.client.model.TransactionMessage;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The post-publish check (tools/smoke.sh): the astrada-java resolved from the registry is the
 * version just released, and it reads a recorded real API response.
 */
public class Smoke {
    public static void main(String[] args) throws Exception {
        String expected = args[0];
        if (!expected.equals(Version.SDK_VERSION)) {
            throw new IllegalStateException("resolved astrada-java " + Version.SDK_VERSION + ", expected " + expected);
        }
        JsonObject recording = JsonParser.parseString(new String(Files.readAllBytes(Paths.get(args[1])),
                StandardCharsets.UTF_8)).getAsJsonObject();
        TransactionMessage message = JSON.getGson().fromJson(recording.get("body"), TransactionMessage.class);
        if (message.getId() == null || message.getDateTime() == null) {
            throw new IllegalStateException("the recorded transaction message read without its id or dateTime");
        }
        System.out.println("smoke: astrada-java " + Version.SDK_VERSION + " read transaction message " + message.getId()
                + " (" + Version.USER_AGENT + ")");
    }
}
