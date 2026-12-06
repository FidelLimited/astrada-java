package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.model.BankAccountStateChangedWebhookPayload;
import co.astrada.client.model.BankLinkCompletedWebhookPayload;
import co.astrada.client.model.BankTransactionCreatedWebhookPayload;
import co.astrada.client.model.BankTransactionDeletedWebhookPayload;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.Cardholder;
import co.astrada.client.model.MerchantEnrichmentWebhookPayload;
import co.astrada.client.model.NetworkBulkFeedWebhookPayload;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionMatchCreatedWebhookPayload;
import co.astrada.client.model.TransactionMatchDeletedWebhookPayload;
import co.astrada.client.model.TransactionMessage;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * WebhookVerifier lets a top-level {@code eventType} in the signed body win over the unsigned
 * header. That is safe only while no resource sent as a webhook body has an {@code eventType} field
 * of its own (it would then be the resource's value, not the delivery's type). This fails when a
 * model of a webhook body gains one, or when a body sample on the public Event types page
 * (src/test/resources/docs/event-types.md, api-spec's copy) has a top-level eventType other than
 * the delivery's own type, so the rule is looked at again first. Since api-spec #715 the page shows
 * the delivery's type as a top-level eventType on the bodies, which is the meaning the rule
 * assumes. The page covers every event type; transaction.match.deleted, which the page leaves out
 * on purpose, comes from src/test/resources/webhooks/undocumented-events.md. The models checked are
 * every event type's model, the bank, match, bulk feed and enrichment payloads (api-spec #743)
 * included.
 */
class WebhookTypeTrustTest {
    @Test
    void noWebhookBodyModelHasItsOwnEventTypeField() throws Exception {
        for (Class<?> model : Arrays.asList(Transaction.class, TransactionMessage.class, CardSubscription.class,
                Cardholder.class, BankLinkCompletedWebhookPayload.class, BankAccountStateChangedWebhookPayload.class,
                BankTransactionCreatedWebhookPayload.class, BankTransactionDeletedWebhookPayload.class,
                TransactionMatchCreatedWebhookPayload.class, TransactionMatchDeletedWebhookPayload.class,
                NetworkBulkFeedWebhookPayload.class, MerchantEnrichmentWebhookPayload.class)) {
            for (Field f : model.getDeclaredFields()) {
                if (f.getName().startsWith("SERIALIZED_NAME_") && f.getType() == String.class) {
                    f.setAccessible(true);
                    assertFalse("eventType".equals(f.get(null)), model.getSimpleName() + " has an eventType field");
                }
            }
        }
    }

    @Test
    void anEventTypesPageSamplesTopLevelEventTypeIsItsOwnType() throws Exception {
        List<WebhookHandlerTest.Sample> samples = WebhookHandlerTest.samples().stream()
                .filter(sample -> sample.event != null).collect(Collectors.toList());
        // Every event type this SDK knows has a body sample on the page, so none goes unchecked.
        for (EventType<?> type : EventType.values()) {
            assertTrue(samples.stream().anyMatch(sample -> type.getName().equals(sample.event)),
                    type.getName() + " has no body sample on the Event types page");
        }
        for (WebhookHandlerTest.Sample sample : samples) {
            com.google.gson.JsonElement body = JsonParser.parseString(sample.json);
            if (body.isJsonObject() && body.getAsJsonObject().has("eventType")) {
                com.google.gson.JsonElement type = body.getAsJsonObject().get("eventType");
                assertTrue(type.isJsonPrimitive() && sample.event.equals(type.getAsString()),
                        sample.event + ": a body sample's top-level eventType is not the delivery's type; "
                        + "revisit WebhookVerifier.eventType");
            }
        }
    }
}
