package co.astrada.client;

import co.astrada.client.model.AbstractOpenApiSchema;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Checks, before a request is sent, that a body has every top-level field its model requires.
 * Hand-written; the client methods call it. The API would answer 400 "Request failed validation".
 */
public final class RequiredFields {
    private RequiredFields() {}

    /**
     * {@code value} written by {@code model}'s adapter. The unchecked cast is safe because the only
     * caller passes {@code model = modelOf(value.getClass())}, which is always {@code value}'s own
     * class or one of its superclasses. Do not call it with a model the value is not an instance of.
     */
    @SuppressWarnings("unchecked")
    private static <M> JsonElement toTree(Class<M> model, Object value) {
        return JSON.getGson().getAdapter(model).toJsonTree((M) value);
    }

    /** The first class in {@code type}'s superclass chain that is a generated model, or null. */
    static Class<?> modelOf(Class<?> type) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            // An anonymous or local subclass is never the model, even when declared in its package.
            if (!c.isAnonymousClass() && !c.isLocalClass() && c.getPackage() != null
                    && c.getPackage().getName().equals("co.astrada.client.model")) {
                return c;
            }
        }
        return null;
    }

    /**
     * Throws {@link IllegalArgumentException} naming the first required top-level field that
     * {@code body} lacks, as {@code CreateWebhook: body field "eventTypes" is required}. For a body
     * of one of several shapes, the discriminator ({@code discriminator}, when the definition has
     * one) is checked first, then the fields of the shape given.
     *
     * @param operationId the operation, for the message
     * @param body the body; null is checked by the caller
     * @param discriminator the property that names the shape, or null
     */
    public static void check(String operationId, Object body, String discriminator) {
        if (body == null) {
            return;
        }
        Object value = body instanceof AbstractOpenApiSchema ? ((AbstractOpenApiSchema) body).getActualInstanceRecursively() : body;
        if (value == null) {
            throw new IllegalArgumentException(operationId + ": body has no shape set");
        }
        Class<?> model = modelOf(value.getClass());
        if (model == null) {
            return;
        }
        // Written by the model's own adapter, so a subclass (which Gson writes as null when it is
        // anonymous) is checked by its model's fields.
        JsonElement tree = toTree(model, value);
        if (!tree.isJsonObject()) {
            return; // a body that is not an object (an enum value, for one) has no fields to check
        }
        JsonObject json = tree.getAsJsonObject();
        List<String> required = new ArrayList<>(requiredOf(model));
        Collections.sort(required);
        if (discriminator != null && required.remove(discriminator)) {
            required.add(0, discriminator);
        }
        for (String field : required) {
            if (!json.has(field)) {
                throw new IllegalArgumentException(operationId + ": body field \"" + field + "\" is required");
            }
        }
    }

    /**
     * The model's required top-level fields (its generated {@code openapiRequiredFields}). A
     * subclass of a model (an anonymous {@code new WebhookCreateParams() {{ ... }}}, a mock) has
     * its model's; a class with no model among its superclasses (a list, a string) has none.
     *
     * @throws IllegalStateException a generated model without that field: the generator changed,
     *     and the check must not quietly stop working
     */
    @SuppressWarnings("unchecked")
    public static Collection<String> requiredOf(Class<?> type) {
        Class<?> model = modelOf(type);
        if (model == null) {
            return Collections.emptyList();
        }
        try {
            Field f = model.getField("openapiRequiredFields");
            Object v = f.get(null);
            if (!(v instanceof Collection)) {
                throw new IllegalStateException(model.getName() + ".openapiRequiredFields is not a collection");
            }
            return (Collection<String>) v;
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new IllegalStateException(model.getName() + " has no readable openapiRequiredFields: the generated "
                    + "models changed, and required body fields would no longer be checked", e);
        }
    }
}
