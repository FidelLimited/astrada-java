package co.astrada.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * What the README section "New fields and values" promises: an enum value the SDK does not know
 * reads as UNKNOWN_DEFAULT_OPEN_API with the value as sent kept, and toJson() writes back a null
 * the API sent for a nullable field, while a model built in code still leaves unset fields out.
 */
class UnknownValuesAndNullsTest {
    private static JsonObject stub(String name) throws Exception {
        String text = new String(Files.readAllBytes(Paths.get("mock/mappings/" + name + ".json")), StandardCharsets.UTF_8);
        return JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("response").getAsJsonObject("jsonBody");
    }

    // Card.network is nullable in the spec; an unknown value used to read as null.
    @Test
    void unknownValueOfNullableEnumReadsAsUnknownAndKeepsTheRawValue() throws Exception {
        JsonObject body = stub("GetCard");
        body.addProperty("network", "discover");

        Card card = Card.fromJson(body.toString());

        assertEquals(Card.NetworkEnum.UNKNOWN_DEFAULT_OPEN_API, card.getNetwork());
        assertEquals("discover", card.getAdditionalProperty("network"));
        JsonObject written = JsonParser.parseString(card.toJson()).getAsJsonObject();
        assertEquals("discover", written.get("network").getAsString());
    }

    @Test
    void nullOfNullableEnumStaysNull() throws Exception {
        JsonObject body = stub("GetCard");
        body.add("network", com.google.gson.JsonNull.INSTANCE);

        Card card = Card.fromJson(body.toString());

        assertNull(card.getNetwork());
        assertNull(card.getAdditionalProperty("network"));
    }

    // CardSubscription.bankAccountId is nullable; the API sends null when there is no bank account.
    @Test
    void toJsonKeepsANullTheApiSent() throws Exception {
        JsonObject body = stub("GetCardSubscription");
        body.add("bankAccountId", com.google.gson.JsonNull.INSTANCE);

        CardSubscription subscription = CardSubscription.fromJson(body.toString());
        JsonObject written = JsonParser.parseString(subscription.toJson()).getAsJsonObject();

        assertTrue(written.has("bankAccountId"), written.toString());
        assertTrue(written.get("bankAccountId").isJsonNull());
        assertEquals(subscription, CardSubscription.fromJson(subscription.toJson()));
    }

    @Test
    void toJsonLeavesOutAFieldTheApiDidNotSend() throws Exception {
        JsonObject body = stub("GetCardSubscription");
        body.remove("bankAccountId");

        CardSubscription subscription = CardSubscription.fromJson(body.toString());

        assertFalse(JsonParser.parseString(subscription.toJson()).getAsJsonObject().has("bankAccountId"));
    }

    @Test
    void toJsonWritesAValueSetAfterReadingNull() throws Exception {
        JsonObject body = stub("GetCardSubscription");
        body.add("bankAccountId", com.google.gson.JsonNull.INSTANCE);
        CardSubscription subscription = CardSubscription.fromJson(body.toString());
        UUID id = UUID.fromString("5dec2c49-0aa5-4683-a317-427eb5d115f3");

        subscription.setBankAccountId(id);

        assertEquals(id.toString(),
            JsonParser.parseString(subscription.toJson()).getAsJsonObject().get("bankAccountId").getAsString());
    }

    // Request bodies: a model built in code writes no nulls for fields left unset, as before.
    @Test
    void modelsBuiltInCodeWriteNoNulls() {
        CardSubscription built = new CardSubscription().id(UUID.randomUUID());
        assertFalse(JsonParser.parseString(built.toJson()).getAsJsonObject().has("bankAccountId"));

        EnrollmentLinkCreateParams params = new EnrollmentLinkCreateParams()
            .subaccountId(UUID.randomUUID())
            .kind(EnrollmentLinkCreateParams.KindEnum.CARDHOLDER);
        JsonObject written = JsonParser.parseString(params.toJson()).getAsJsonObject();
        for (String key : written.keySet()) {
            assertFalse(written.get(key).isJsonNull(), key + " written as null");
        }
    }
}
