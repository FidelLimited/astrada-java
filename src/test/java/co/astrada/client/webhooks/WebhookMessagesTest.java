package co.astrada.client.webhooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.Strictness;
import co.astrada.client.model.TransactionWebhookPayloadMessage;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** WebhookEvent.getMessages: a transaction webhook's _embedded.messages as the SDK's model. Hand-written. */
class WebhookMessagesTest {
    private static final String M1 = "2d3e4f5a-6b7c-4d8e-9f0a-1b2c3d4e5f6a";
    private static final String M2 = "3e4f5a6b-7c8d-4e9f-8a1b-2c3d4e5f6a7b";
    private static final String HEAD = "{\"_links\":{\"self\":{\"href\":\"/transactions/0b4f3c5e-8a1d-4f2b-9c3e-6d7a8b9c0d1e\"},"
            + "\"messages\":[{\"href\":\"/transaction-messages/" + M1 + "\"},{\"href\":\"/transaction-messages/" + M2 + "\"}]},"
            + "\"id\":\"0b4f3c5e-8a1d-4f2b-9c3e-6d7a8b9c0d1e\",\"status\":\"SETTLED\",\"supersededMessageIds\":[\"" + M2 + "\"]";
    private static final String MESSAGE_1 = "{\"_links\":{\"self\":{\"href\":\"/transaction-messages/" + M1 + "\"}},"
            + "\"approvalCode\":\"537254\",\"bankData\":null,\"cardholderBillingAmount\":0.81,\"cardholderBillingCurrency\":\"GBP\","
            + "\"dateTime\":\"2024-04-24T13:39:45\",\"id\":\"" + M1 + "\",\"messageType\":\"FINL_ADVC\",\"network\":\"MASTERCARD\","
            + "\"result\":\"APPROVED\",\"superseded\":false,\"traceId\":null,\"transactionAmount\":1.00,"
            + "\"transactionCurrency\":\"USD\",\"transactionReference\":\"IWVQ22_2024-04-24\"}";
    // A short message: fields the model requires are missing.
    private static final String MESSAGE_2 = "{\"id\":\"" + M2 + "\",\"messageType\":\"AUTH_REQU\",\"superseded\":true}";
    private static final String WITH_MESSAGES = HEAD + ",\"_embedded\":{\"messages\":[" + MESSAGE_1 + "," + MESSAGE_2 + "]}}";

    private static WebhookEvent event(String type, String body) {
        return WebhookEvent.parseStored("msg_1", type, body);
    }

    @Test
    void aTransactionWebhookGivesItsMessagesTyped() {
        for (String type : new String[] {WebhookEvent.TRANSACTION_CREATED, WebhookEvent.TRANSACTION_UPDATED}) {
            List<TransactionWebhookPayloadMessage> messages = event(type, WITH_MESSAGES).getMessages();
            assertEquals(2, messages.size());
            TransactionWebhookPayloadMessage first = messages.get(0);
            assertEquals(M1, first.getId().toString());
            assertEquals(TransactionWebhookPayloadMessage.MessageTypeEnum.FINL_ADVC, first.getMessageType());
            assertEquals(0, new BigDecimal("1.00").compareTo(first.getTransactionAmount()));
            assertEquals("537254", first.getApprovalCode());
            assertEquals("2024-04-24T13:39:45", first.getDateTime());
            assertEquals(Boolean.FALSE, first.getSuperseded());
            // A required field the message lacks reads as null.
            assertEquals(Boolean.TRUE, messages.get(1).getSuperseded());
            assertNull(messages.get(1).getApprovalCode());
            assertThrows(UnsupportedOperationException.class, () -> messages.add(null));
        }
    }

    @Test
    void aTransactionWebhookWithoutMessagesGivesAnEmptyList() {
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_CREATED, HEAD + "}").getMessages());
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_CREATED, HEAD + ",\"_embedded\":{}}").getMessages());
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_UPDATED, HEAD + ",\"_embedded\":{\"messages\":[]}}").getMessages());
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_UPDATED, HEAD + ",\"_embedded\":{\"messages\":null}}").getMessages());
    }

    @Test
    void otherEventTypesGiveAnEmptyList() {
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_MESSAGE_CREATED, WITH_MESSAGES).getMessages());
        assertEquals(List.of(), event(WebhookEvent.CARD_SUBSCRIPTION_UPDATED, WITH_MESSAGES).getMessages());
        assertEquals(List.of(), event("some.new.event", WITH_MESSAGES).getMessages());
    }

    @Test
    void aBodyOrMessageThatDoesNotFitNeverThrows() {
        // Not a JSON object: getData() and getTransaction() throw a payload error; getMessages() does not.
        for (String body : new String[] {"[1,2]", "\"text\"", "not json"}) {
            WebhookEvent e = event(WebhookEvent.TRANSACTION_CREATED, body);
            assertThrows(WebhookEvent.WebhookPayloadException.class, e::getTransaction);
            assertEquals(List.of(), e.getMessages());
        }
        // A message that does not fit the model is left out; the others are kept.
        String body = HEAD + ",\"_embedded\":{\"messages\":[1,{\"id\":\"not-a-uuid\"},{\"id\":{}},"
                + "{\"id\":\"" + M2 + "\",\"dateTime\":{}},{\"id\":\"" + M2 + "\",\"_links\":[]},"
                + "{\"id\":\"" + M2 + "\",\"transactionAmount\":\"lots\"},{\"id\":\"" + M2 + "\",\"superseded\":[1]},"
                + MESSAGE_1 + "]}}";
        List<TransactionWebhookPayloadMessage> messages = event(WebhookEvent.TRANSACTION_UPDATED, body).getMessages();
        assertEquals(1, messages.size());
        assertEquals(M1, messages.get(0).getId().toString());
        // _embedded or messages of the wrong shape.
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_UPDATED, HEAD + ",\"_embedded\":[]}").getMessages());
        assertEquals(List.of(), event(WebhookEvent.TRANSACTION_UPDATED, HEAD + ",\"_embedded\":{\"messages\":{}}}").getMessages());
    }

    @Test
    void strictModeDoesNotMakeTheAccessorThrow() throws Exception {
        List<TransactionWebhookPayloadMessage> messages = Strictness.with(true,
                () -> event(WebhookEvent.TRANSACTION_CREATED, WITH_MESSAGES).getMessages());
        assertEquals(2, messages.size());
    }

    @Test
    void aListenerReadsTheMessagesOfADelivery() throws Exception {
        String secret = Base64.getEncoder().encodeToString("a-test-secret-of-32-bytes-long!!".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Map<String, String> headers = WebhookTestSigner.sign(secret, WITH_MESSAGES);
        headers.put("webhook-event-type", WebhookEvent.TRANSACTION_UPDATED);
        List<String> seen = new ArrayList<>();
        boolean handled = new WebhookHandler(secret)
                .on(EventType.TRANSACTION_UPDATED, (transaction, event) -> {
                    for (TransactionWebhookPayloadMessage m : event.getMessages()) {
                        seen.add(m.getId() + " " + m.getMessageTypeRawValue());
                    }
                })
                .handle(WITH_MESSAGES, headers);
        assertTrue(handled);
        assertEquals(List.of(M1 + " FINL_ADVC", M2 + " AUTH_REQU"), seen);
    }
}
