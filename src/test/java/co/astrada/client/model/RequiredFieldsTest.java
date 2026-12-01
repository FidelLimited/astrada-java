package co.astrada.client.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.RequiredFields;
import org.junit.jupiter.api.Test;

/**
 * The body-field check reads each generated model's openapiRequiredFields. If a generator change
 * removed or hid it, the check must fail loudly, not stop checking. Hand-written.
 */
class RequiredFieldsTest {
    /** Stands for a generated model without openapiRequiredFields (same package as the models). */
    static class ModelWithoutTheField {
    }

    @Test
    void theGeneratedModelsHaveTheirRequiredFields() {
        assertTrue(RequiredFields.requiredOf(SubaccountCreateParams.class).contains("name"));
        assertTrue(RequiredFields.requiredOf(WebhookCreateParams.class).contains("eventTypes"));
        assertEquals(0, RequiredFields.requiredOf(String.class).size(), "a non-model body has none");
    }

    @Test
    void aModelWithoutTheFieldFailsLoudly() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> RequiredFields.requiredOf(ModelWithoutTheField.class));
        assertTrue(e.getMessage().contains("openapiRequiredFields"), e.getMessage());
        assertThrows(IllegalStateException.class,
                () -> RequiredFields.check("Example", new ModelWithoutTheField(), null));
    }

    // A subclass of a generated model (anonymous, or a mock) is checked by its model's fields.
    @Test
    @SuppressWarnings("serial")
    void aSubclassOfAModelIsCheckedToo() {
        WebhookCreateParams anonymous = new WebhookCreateParams() {
            {
                url(java.net.URI.create("https://example.com/h"));
                subaccountId(java.util.UUID.randomUUID());
            }
        };
        assertTrue(RequiredFields.requiredOf(anonymous.getClass()).contains("eventTypes"));
        assertEquals(RequiredFields.requiredOf(WebhookCreateParams.class), RequiredFields.requiredOf(anonymous.getClass()));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> RequiredFields.check("CreateWebhook", anonymous, null));
        assertEquals("CreateWebhook: body field \"eventTypes\" is required", e.getMessage());
    }

    // A model whose JSON is not an object (an enum value) has no fields: never a "required" error.
    @Test
    void aNonObjectModelBodyIsNotChecked() {
        CardSubscriptionDeactivationReason value = CardSubscriptionDeactivationReason.values()[0];
        assertDoesNotThrow(() -> RequiredFields.check("Example", value, null));
        // The early return comes before the discriminator is looked at.
        assertDoesNotThrow(() -> RequiredFields.check("Example", value, "network"));
    }

    // A required field set to null counts as missing (the rule shared with TS and Python).
    @Test
    void aNullRequiredFieldIsMissing() {
        WebhookCreateParams body = new WebhookCreateParams().url(java.net.URI.create("https://example.com/h"))
                .subaccountId(java.util.UUID.randomUUID()).eventTypes(null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> RequiredFields.check("CreateWebhook", body, null));
        assertEquals("CreateWebhook: body field \"eventTypes\" is required", e.getMessage());
    }
}
