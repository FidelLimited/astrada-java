package co.astrada.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.model.Card;
import co.astrada.client.model.CardSubscriptionList;
import co.astrada.client.model.EnrollmentLink;
import co.astrada.client.model.EnrollmentLinkCreateResult;
import co.astrada.client.model.EnrollmentLinkDetail;
import co.astrada.client.model.BankLinkList;
import co.astrada.client.model.SimulateTransactionAccepted;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.SubaccountConfigurationVISABulkEnrollment;
import co.astrada.client.model.SubaccountList;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionList;
import co.astrada.client.model.TransactionMessage;
import co.astrada.client.model.Webhook;
import co.astrada.client.model.WebhookCreateResult;
import co.astrada.client.model.WebhookList;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * E5: every recorded 2xx response (real sandbox answers, api-spec test/recorded/) is read into its
 * model, written back, and compared with the recording value by value. A dropped field, a null
 * turned absent, a lost enum value or a rounded amount fails. The only allowed difference: a
 * timestamp written in another form for the same instant (ALLOWED below).
 */
class RoundTripTest {
    static final Map<String, Class<?>> RECORDINGS = new LinkedHashMap<>();

    static {
        RECORDINGS.put("GET_bank-links.200.json", BankLinkList.class);
        RECORDINGS.put("GET_card-subscriptions.200.json", CardSubscriptionList.class);
        RECORDINGS.put("GET_cards_id.200.json", Card.class);
        RECORDINGS.put("GET_enrollment-links_id.200.json", EnrollmentLinkDetail.class);
        RECORDINGS.put("GET_subaccounts_id.200.json", Subaccount.class);
        RECORDINGS.put("GET_subaccounts.200.json", SubaccountList.class);
        RECORDINGS.put("GET_transaction-messages_id.200.json", TransactionMessage.class);
        RECORDINGS.put("GET_transactions_id.200.json", Transaction.class);
        RECORDINGS.put("GET_transactions.200.json", TransactionList.class);
        RECORDINGS.put("GET_webhooks_id.200.json", Webhook.class);
        RECORDINGS.put("GET_webhooks.200.json", WebhookList.class);
        RECORDINGS.put("POST_enrollment-links_id_revoke.200.json", EnrollmentLink.class);
        RECORDINGS.put("POST_enrollment-links.201.json", EnrollmentLinkCreateResult.class);
        RECORDINGS.put("POST_simulate_transactions.202.json", SimulateTransactionAccepted.class);
        RECORDINGS.put("POST_webhooks.201.json", WebhookCreateResult.class);
    }

    static JsonObject body(String file) throws Exception {
        try (InputStream in = RoundTripTest.class.getResourceAsStream("/recorded/" + file)) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            JsonObject recording = JsonParser.parseString(text).getAsJsonObject();
            return recording.getAsJsonObject("body");
        }
    }

    @Test
    void everyRecordedResponseComesBackValueForValue() throws Exception {
        List<String> differences = new ArrayList<>();
        for (Map.Entry<String, Class<?>> r : RECORDINGS.entrySet()) {
            JsonObject wire = body(r.getKey());
            Object model = JSON.getGson().fromJson(wire.toString(), r.getValue());
            JsonElement written = JSON.getGson().toJsonTree(model);
            compare(r.getKey(), "", wire, written, differences);
        }
        assertEquals(List.of(), differences);
    }

    // E7: the recorded subaccount lists DNK for Visa bulk enrollment. 2.0.1 read it as
    // unknown_default_open_api and lost it; DNK is in the list now, and a code this SDK does not
    // know yet (XKX here) reads as UNKNOWN, keeps its text and is written back in its place.
    @Test
    void aVisaBulkCountryIsNeverLost() throws Exception {
        JsonObject wire = body("GET_subaccounts_id.200.json");
        JsonArray wireCountries = wire.getAsJsonObject("configurations").getAsJsonObject("VISA")
                .getAsJsonObject("bulk-enrollment").getAsJsonArray("countries");
        Subaccount recorded = JSON.getGson().fromJson(wire.toString(), Subaccount.class);
        assertTrue(recorded.getConfigurations().getVISA().getBulkEnrollment().getCountriesRawValues().contains("DNK"));
        assertTrue(recorded.toJson().contains("\"DNK\""));

        wireCountries.add("XKX");
        Subaccount subaccount = JSON.getGson().fromJson(wire.toString(), Subaccount.class);
        SubaccountConfigurationVISABulkEnrollment bulk = subaccount.getConfigurations().getVISA().getBulkEnrollment();
        assertTrue(bulk.getCountries().contains(SubaccountConfigurationVISABulkEnrollment.CountriesEnum.UNKNOWN));
        assertEquals(wireCountries.size(), bulk.getCountriesRawValues().size());
        assertEquals("XKX", bulk.getCountriesRawValues().get(wireCountries.size() - 1));
        JsonArray written = JsonParser.parseString(subaccount.toJson()).getAsJsonObject().getAsJsonObject("configurations")
                .getAsJsonObject("VISA").getAsJsonObject("bulk-enrollment").getAsJsonArray("countries");
        assertEquals(wireCountries, written);
    }

    // C10: an unknown single enum value keeps its text too, and a known one reads as itself.
    @Test
    void anUnknownEnumValueKeepsItsText() throws Exception {
        JsonObject wire = body("GET_transactions_id.200.json");
        wire.addProperty("status", "ON_HOLD");
        Transaction t = JSON.getGson().fromJson(wire.toString(), Transaction.class);
        assertEquals(Transaction.StatusEnum.UNKNOWN, t.getStatus());
        assertEquals("ON_HOLD", t.getStatusRawValue());
        assertTrue(t.toJson().contains("\"status\":\"ON_HOLD\""));
    }

    // C7: the amounts keep their exact decimal value.
    @Test
    void amountsAreExactDecimals() throws Exception {
        JsonObject wire = body("GET_transactions_id.200.json");
        Transaction t = JSON.getGson().fromJson(wire.toString(), Transaction.class);
        assertEquals(new BigDecimal("12.34"), t.getTransactionHoldAmount());
        assertEquals(0, t.getTransactionSettledAmount().signum());
        wire.addProperty("transactionHoldAmount", new BigDecimal("45.00"));
        assertTrue(JSON.getGson().fromJson(wire.toString(), Transaction.class).toJson()
                .contains("\"transactionHoldAmount\":45.00"));
    }

    private static void compare(String file, String path, JsonElement wire, JsonElement written, List<String> out) {
        if (wire.isJsonObject() && written != null && written.isJsonObject()) {
            JsonObject a = wire.getAsJsonObject();
            JsonObject b = written.getAsJsonObject();
            for (String key : a.keySet()) {
                if (!b.has(key)) {
                    out.add(file + " " + path + "/" + key + ": missing after the round trip (was " + a.get(key) + ")");
                } else {
                    compare(file, path + "/" + key, a.get(key), b.get(key), out);
                }
            }
            for (String key : b.keySet()) {
                if (!a.has(key)) {
                    out.add(file + " " + path + "/" + key + ": added (" + b.get(key) + ")");
                }
            }
            return;
        }
        if (wire.isJsonArray() && written != null && written.isJsonArray()) {
            JsonArray a = wire.getAsJsonArray();
            JsonArray b = written.getAsJsonArray();
            if (a.size() != b.size()) {
                out.add(file + " " + path + ": " + a.size() + " values became " + b.size());
                return;
            }
            for (int i = 0; i < a.size(); i++) {
                compare(file, path + "[" + i + "]", a.get(i), b.get(i), out);
            }
            return;
        }
        if (wire.equals(written) || allowed(wire, written)) {
            return;
        }
        out.add(file + " " + path + ": " + wire + " became " + written);
    }

    /**
     * ALLOWED: the same instant written in another form ({@code .910Z} as {@code .91Z}); and a link
     * the API sent as a bare string ({@code _links.self} on a transaction message, before
     * service-transactions-platform #825 reaches production) written as {@code {"href": ...}}.
     */
    private static boolean allowed(JsonElement wire, JsonElement written) {
        if (written != null && written.isJsonObject() && wire.isJsonPrimitive()
                && written.getAsJsonObject().size() == 1 && wire.equals(written.getAsJsonObject().get("href"))) {
            return true;
        }
        if (written == null || !wire.isJsonPrimitive() || !written.isJsonPrimitive()) {
            return false;
        }
        if (wire.getAsJsonPrimitive().isNumber() && written.getAsJsonPrimitive().isNumber()) {
            return new BigDecimal(wire.getAsString()).compareTo(new BigDecimal(written.getAsString())) == 0
                    && wire.getAsString().equals(written.getAsString());
        }
        try {
            return OffsetDateTime.parse(wire.getAsString()).toInstant()
                    .equals(OffsetDateTime.parse(written.getAsString()).toInstant());
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
