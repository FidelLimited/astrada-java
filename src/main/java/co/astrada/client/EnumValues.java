package co.astrada.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Keeps the text of list enum values the SDK does not know (for example a new country code), for
 * the generated models' {@code get...RawValues()} getters and {@code toJson()}. Hand-written.
 */
public final class EnumValues {
    private EnumValues() {}

    /** The values of a JSON array as text (null for a JSON null). */
    public static List<String> texts(JsonArray array) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array) {
            out.add(e == null || e.isJsonNull() ? null : e.isJsonPrimitive() ? e.getAsString() : e.toString());
        }
        return out;
    }

    /**
     * The raw values of a list enum field: the text kept from the JSON read while the field still
     * holds {@code unknown}, otherwise each value's own text.
     */
    public static <E> List<String> raw(Collection<E> values, E unknown, Object kept, Function<E, Object> value) {
        if (values == null) {
            return null;
        }
        if (kept instanceof List && values.contains(unknown)) {
            List<String> out = new ArrayList<>();
            for (Object o : (List<?>) kept) {
                out.add(o == null ? null : String.valueOf(o));
            }
            return Collections.unmodifiableList(out);
        }
        List<String> out = new ArrayList<>();
        for (E e : values) {
            out.add(e == null ? null : String.valueOf(value.apply(e)));
        }
        return Collections.unmodifiableList(out);
    }
}
