package co.astrada.client.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.astrada.client.webhooks.EventType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * SDK 3.1 enum types: src/test/resources/sdk-enums.json is api-spec's SDK enum table
 * (copied there at each generation). Every type is a top-level enum in this package
 * with exactly the table's members and values (EventType is co.astrada.client.webhooks.EventType),
 * each nested enum bridges to its type, each enum field has a typed accessor, and a value this SDK
 * does not know round-trips through the accessor, the raw-value getter and toJson().
 */
class EnumTableTest {
    private static final String UNKNOWN = "UNKNOWN_DEFAULT_OPEN_API";
    private static final String TEST_VALUE = "sdk_test_unknown_value";
    private static final Path MODELS = Paths.get("src/main/java/co/astrada/client/model");

    private static List<JsonObject> types() throws Exception {
        JsonObject table = JsonParser.parseString(new String(
            Files.readAllBytes(Paths.get("src/test/resources/sdk-enums.json")), StandardCharsets.UTF_8))
            .getAsJsonObject();
        List<JsonObject> out = new ArrayList<>();
        table.getAsJsonArray("types").forEach(t -> out.add(t.getAsJsonObject()));
        return out;
    }

    private static Map<String, JsonObject> members(JsonObject type) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        type.getAsJsonArray("members").forEach(m -> out.put(m.getAsJsonObject().get("name").getAsString(),
            m.getAsJsonObject()));
        return out;
    }

    private static Map<String, Class<?>> topLevel() throws Exception {
        Map<String, Class<?>> out = new LinkedHashMap<>();
        for (JsonObject t : types()) {
            String name = t.get("name").getAsString();
            if (!name.equals("EventType")) {
                out.put(name, Class.forName("co.astrada.client.model." + name));
            }
        }
        return out;
    }

    private static List<Class<?>> models() throws Exception {
        List<Class<?>> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(MODELS)) {
            for (Path f : files.sorted().collect(Collectors.toList())) {
                String file = f.getFileName().toString();
                if (file.endsWith(".java")) {
                    out.add(Class.forName("co.astrada.client.model." + file.replace(".java", "")));
                }
            }
        }
        return out;
    }

    private static Object constant(Class<?> type, String name) throws Exception {
        return type.getField(name).get(null);
    }

    private static String value(Object constant) throws Exception {
        return (String) constant.getClass().getMethod("getValue").invoke(constant);
    }

    private static Object fromValue(Class<?> type, String value) throws Exception {
        return type.getMethod("fromValue", String.class).invoke(null, value);
    }

    @Test
    void everyTypeIsATopLevelEnumWithExactlyItsMembersAndValues() throws Exception {
        for (JsonObject t : types()) {
            String name = t.get("name").getAsString();
            if (name.equals("EventType")) {
                continue;
            }
            Class<?> type = Class.forName("co.astrada.client.model." + name);
            assertTrue(type.isEnum(), name);
            List<String> expected = new ArrayList<>(members(t).keySet());
            expected.add(UNKNOWN);
            List<String> actual = new ArrayList<>();
            for (Object c : type.getEnumConstants()) {
                actual.add(((Enum<?>) c).name());
            }
            assertEquals(expected, actual, name);
            List<String> values = new ArrayList<>();
            t.getAsJsonArray("values").forEach(v -> values.add(v.getAsString()));
            assertEquals(values, new ArrayList<>(members(t).values()).stream()
                .map(m -> m.get("value").getAsString()).collect(Collectors.toList()), name);
            for (JsonObject m : members(t).values()) {
                Object c = constant(type, m.get("name").getAsString());
                assertEquals(m.get("value").getAsString(), value(c), name + "." + m.get("name"));
                assertSame(c, fromValue(type, m.get("value").getAsString()));
                boolean deprecated = m.has("deprecated") && !m.get("deprecated").isJsonNull()
                    && !(m.get("deprecated").isJsonPrimitive() && m.get("deprecated").getAsJsonPrimitive().isBoolean()
                        && !m.get("deprecated").getAsBoolean());
                assertEquals(deprecated, type.getField(m.get("name").getAsString()).isAnnotationPresent(Deprecated.class),
                    name + "." + m.get("name") + " @Deprecated");
            }
            assertSame(constant(type, UNKNOWN), fromValue(type, TEST_VALUE), name);
            // The UNKNOWN alias, except where the API itself has an UNKNOWN value.
            assertSame(members(t).containsKey("UNKNOWN") ? constant(type, "UNKNOWN") : constant(type, UNKNOWN),
                type.getField("UNKNOWN").get(null), name + ".UNKNOWN");
        }
    }

    @Test
    void theNewTypesReadNullAsNull() throws Exception {
        for (Map.Entry<String, Class<?>> e : topLevel().entrySet()) {
            if (!e.getKey().equals("CardSubscriptionDeactivationReason")) {
                assertNull(fromValue(e.getValue(), null), e.getKey());
            }
        }
    }

    // The package's top-level enums are the table's types, no more and no fewer.
    @Test
    void thePackageHasExactlyTheTablesTopLevelEnums() throws Exception {
        TreeSet<String> actual = new TreeSet<>();
        for (Class<?> c : models()) {
            if (c.isEnum()) {
                actual.add(c.getSimpleName());
            }
        }
        assertEquals(new TreeSet<>(topLevel().keySet()), actual);
        assertEquals(types().size() - 1, actual.size());
    }

    @Test
    void webhooksEventTypeHasTheTablesEventTypeNamesAndValues() throws Exception {
        JsonObject table = types().stream().filter(t -> t.get("name").getAsString().equals("EventType"))
            .findFirst().orElseThrow(AssertionError::new);
        Map<String, String> expected = new LinkedHashMap<>();
        members(table).forEach((n, m) -> expected.put(n, m.get("value").getAsString()));
        Map<String, String> actual = new LinkedHashMap<>();
        Map<String, String> typed = new LinkedHashMap<>();
        for (Field f : EventType.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == EventType.class) {
                // A _TYPED constant is the typed twin of the table's constant without the suffix,
                // with the same value; the table lists the name once.
                String value = ((EventType<?>) f.get(null)).getName();
                if (f.getName().endsWith("_TYPED")) {
                    typed.put(f.getName().substring(0, f.getName().length() - "_TYPED".length()), value);
                } else {
                    actual.put(f.getName(), value);
                }
            }
        }
        for (Map.Entry<String, String> t : typed.entrySet()) {
            assertEquals(t.getValue(), expected.get(t.getKey()), t.getKey() + "_TYPED");
        }
        assertEquals(new TreeSet<>(expected.entrySet().stream().map(Object::toString).collect(Collectors.toList())),
            new TreeSet<>(actual.entrySet().stream().map(Object::toString).collect(Collectors.toList())));
        assertEquals(new TreeSet<>(expected.values()),
            EventType.values().stream().map(EventType::getName).collect(Collectors.toCollection(TreeSet::new)));
        assertFalse(Files.exists(MODELS.resolve("EventType.java")));
    }

    // Each nested enum with a bridge maps every constant to the type's constant of the same name and
    // value (old names keep working; toX() round-trips every value).
    @Test
    void nestedEnumsBridgeToTheirTypeByNameAndValue() throws Exception {
        int bridges = 0;
        for (Class<?> model : models()) {
            for (Class<?> nested : model.getDeclaredClasses()) {
                if (!nested.isEnum()) {
                    continue;
                }
                for (Method to : nested.getDeclaredMethods()) {
                    if (!to.getName().startsWith("to") || to.getName().equals("toString") || to.getParameterCount() != 0) {
                        continue;
                    }
                    bridges++;
                    for (Object c : nested.getEnumConstants()) {
                        String name = ((Enum<?>) c).name();
                        Object bridged = to.invoke(c);
                        if (to.getReturnType() == EventType.class) {
                            if (name.equals(UNKNOWN)) {
                                assertNull(bridged);
                            } else {
                                assertEquals(value(c), ((EventType<?>) bridged).getName());
                                assertSame(EventType.of(value(c)), bridged);
                            }
                            continue;
                        }
                        assertEquals(name, ((Enum<?>) bridged).name(), model.getSimpleName() + "." + nested.getSimpleName());
                        assertEquals(value(c), value(bridged));
                        assertSame(bridged, fromValue(to.getReturnType(), value(c)));
                    }
                }
            }
        }
        assertTrue(bridges > 100, "bridges: " + bridges);
    }

    /** One typed accessor: the model, the field, the accessor, the type it returns. */
    private static final class Accessor {
        final Class<?> model;
        final Field field;
        final Method method;
        final Class<?> type;
        final boolean list;

        Accessor(Class<?> model, Field field, Method method, Class<?> type, boolean list) {
            this.model = model;
            this.field = field;
            this.method = method;
            this.type = type;
            this.list = list;
        }

        String json() {
            return field.getAnnotation(SerializedName.class).value();
        }

        @Override
        public String toString() {
            return model.getSimpleName() + "." + method.getName() + "()";
        }
    }

    private static List<Accessor> accessors() throws Exception {
        Set<Class<?>> typed = new LinkedHashSet<>(topLevel().values());
        typed.add(EventType.class);
        List<Accessor> out = new ArrayList<>();
        for (Class<?> model : models()) {
            if (model.isEnum()) {
                continue;
            }
            for (Method m : model.getDeclaredMethods()) {
                if (!Modifier.isPublic(m.getModifiers()) || Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 0) {
                    continue;
                }
                Class<?> type = m.getReturnType();
                boolean list = false;
                if (Collection.class.isAssignableFrom(type) && m.getGenericReturnType() instanceof ParameterizedType) {
                    Type arg = ((ParameterizedType) m.getGenericReturnType()).getActualTypeArguments()[0];
                    type = (Class<?>) (arg instanceof ParameterizedType ? ((ParameterizedType) arg).getRawType() : arg);
                    list = true;
                }
                if (!typed.contains(type)) {
                    continue;
                }
                Field field;
                try {
                    field = model.getDeclaredField(m.getName());
                } catch (NoSuchFieldException e) {
                    continue; // a getter such as getDeactivationReason(), not an accessor
                }
                Accessor a = new Accessor(model, field, m, type, list);
                if (nestedType(a).getDeclaringClass() == model && nestedType(a).isEnum()) {
                    out.add(a);
                }
            }
        }
        return out;
    }

    private static Class<?> nestedType(Accessor a) {
        Type t = a.field.getGenericType();
        if (t instanceof ParameterizedType) {
            return (Class<?>) ((ParameterizedType) t).getActualTypeArguments()[0];
        }
        return (Class<?>) t;
    }

    private static Collection<Object> collectionLike(Accessor a, Object item) {
        Collection<Object> c = Set.class.isAssignableFrom(a.field.getType()) ? new LinkedHashSet<>() : new ArrayList<>();
        c.add(item);
        return c;
    }

    // The accessor gives the type's constant for each known value, and null for null.
    @Test
    void eachAccessorReturnsTheTypesConstantForEveryKnownValue() throws Exception {
        List<Accessor> all = accessors();
        assertTrue(all.size() > 100, "accessors: " + all.size());
        for (Accessor a : all) {
            Object model = a.model.getConstructor().newInstance();
            Method setter = a.model.getMethod(a.method.getName(), a.field.getType());
            setter.invoke(model, new Object[] {null});
            assertNull(a.method.invoke(model), a.toString());
            for (Object c : nestedType(a).getEnumConstants()) {
                if (((Enum<?>) c).name().equals(UNKNOWN)) {
                    continue;
                }
                setter.invoke(model, a.list ? collectionLike(a, c) : c);
                Object read = a.method.invoke(model);
                Object item = a.list ? ((Collection<?>) read).iterator().next() : read;
                if (a.type == EventType.class) {
                    assertSame(EventType.of(value(c)), item, a.toString());
                } else {
                    assertSame(fromValue(a.type, value(c)), item, a.toString());
                    assertEquals(((Enum<?>) c).name(), ((Enum<?>) item).name(), a.toString());
                }
            }
        }
    }

    // A response with "sdk_test_unknown_value" in an enum field: the getter reads UNKNOWN, the
    // accessor the type's UNKNOWN (an event type keeps its name), the raw-value getter the text, and
    // toJson() writes the text back.
    @Test
    void anUnknownValueRoundTripsThroughEveryEnumField() throws Exception {
        for (Accessor a : accessors()) {
            JsonObject body = new JsonObject();
            if (a.list) {
                JsonArray values = new JsonArray();
                values.add(TEST_VALUE);
                body.add(a.json(), values);
            } else {
                body.addProperty(a.json(), TEST_VALUE);
            }
            Object model = a.model.getMethod("fromJson", String.class).invoke(null, body.toString());
            String getter = "get" + Character.toUpperCase(a.method.getName().charAt(0)) + a.method.getName().substring(1);
            Object nested = a.model.getMethod(getter).invoke(model);
            Object nestedItem = a.list ? ((Collection<?>) nested).iterator().next() : nested;
            assertEquals(UNKNOWN, ((Enum<?>) nestedItem).name(), a.toString());
            Object read = a.method.invoke(model);
            Object item = a.list ? ((Collection<?>) read).iterator().next() : read;
            if (a.type == EventType.class) {
                assertEquals(TEST_VALUE, ((EventType<?>) item).getName(), a.toString());
            } else {
                assertSame(constant(a.type, UNKNOWN), item, a.toString());
            }
            Object raw = a.model.getMethod(getter + (a.list ? "RawValues" : "RawValue")).invoke(model);
            assertEquals(a.list ? List.of(TEST_VALUE) : TEST_VALUE, raw, a.toString());
            JsonElement written = JsonParser.parseString((String) a.model.getMethod("toJson").invoke(model))
                .getAsJsonObject().get(a.json());
            assertEquals(body.get(a.json()), written, a.toString());
        }
    }

    // Every table site that is a property of a model this SDK has gets an accessor there.
    @Test
    void everyModelPropertySiteHasAnAccessor() throws Exception {
        Set<String> have = new TreeSet<>();
        for (Accessor a : accessors()) {
            have.add(a.model.getSimpleName() + "." + a.method.getName());
        }
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (JsonObject t : types()) {
            for (JsonElement s : t.getAsJsonArray("sites")) {
                String pointer = s.getAsJsonObject().get("pointer").getAsString();
                java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("^#/components/schemas/([^/]+)/properties/([^/]+)(/items)?$").matcher(pointer);
                if (!m.matches()) {
                    continue;
                }
                String model = Stream.of(m.group(1).split("[^A-Za-z0-9]+")).filter(w -> !w.isEmpty())
                    .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining());
                Class<?> type;
                try {
                    type = Class.forName("co.astrada.client.model." + model);
                    type.getDeclaredField(m.group(2));
                } catch (ClassNotFoundException | NoSuchFieldException e) {
                    continue;
                }
                checked++;
                if (!have.contains(model + "." + m.group(2))) {
                    missing.add(pointer + " (" + t.get("name").getAsString() + ")");
                }
            }
        }
        assertTrue(checked > 100, "checked: " + checked);
        assertEquals(List.of(), missing);
    }

    @Test
    void theTypedReadsUsedInTheReadme() throws Exception {
        TransactionMessage msg = new TransactionMessage().messageType(TransactionMessage.MessageTypeEnum.AUTH_REQU);
        assertSame(MessageType.AUTH_REQU, msg.messageType());
        Transaction transaction = Transaction.fromJson("{\"status\":\"" + TEST_VALUE + "\"}");
        assertSame(TransactionStatus.UNKNOWN_DEFAULT_OPEN_API, transaction.status());
        assertEquals(TEST_VALUE, transaction.getStatusRawValue());
        assertNotNull(MessageType.valueOf("CBCK_ADVC"));
    }

    // Released enums the API later opened to plain strings (the table's compatFields): each model
    // field keeps the nested enum 3.0 shipped, with the same constants, now @Deprecated, and an
    // unknown value still round-trips. (A query parameter entry is a String parameter in Java, as
    // it was in 3.0.)
    @Test
    void eachCompatFieldKeepsItsReleasedEnumDeprecated() throws Exception {
        JsonObject table = JsonParser.parseString(new String(
            Files.readAllBytes(Paths.get("src/test/resources/sdk-enums.json")), StandardCharsets.UTF_8))
            .getAsJsonObject();
        int checked = 0;
        for (JsonElement e : table.getAsJsonArray("compatFields")) {
            JsonObject c = e.getAsJsonObject();
            if (c.get("schema").isJsonNull()) {
                continue;
            }
            String model = Stream.of(c.get("schema").getAsString().split("[^A-Za-z0-9]+")).filter(w -> !w.isEmpty())
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining());
            Class<?> type = Class.forName("co.astrada.client.model." + model);
            String property = c.get("property").getAsString();
            Field field = type.getDeclaredField(property);
            boolean list = Collection.class.isAssignableFrom(field.getType());
            Class<?> nested = list
                ? (Class<?>) ((ParameterizedType) field.getGenericType()).getActualTypeArguments()[0]
                : field.getType();
            String where = model + "." + property;
            assertTrue(nested.isEnum() && nested.getDeclaringClass() == type, where);
            assertTrue(nested.isAnnotationPresent(Deprecated.class), where + " @Deprecated");
            // The @deprecated note names the getter to read instead; it must exist on the model.
            String source = new String(Files.readAllBytes(MODELS.resolve(model + ".java")), StandardCharsets.UTF_8);
            java.util.regex.Matcher hint = java.util.regex.Pattern.compile(
                "\\* @deprecated [^\\n]*? with (get\\w+)\\(\\)\\n(?:[^\\n]*\\n){1,6}?\\s*public enum "
                + nested.getSimpleName() + " ").matcher(source);
            assertTrue(hint.find(), where + ": no @deprecated hint on " + nested.getSimpleName());
            String hinted = hint.group(1);
            assertDoesNotThrow(() -> type.getMethod(hinted), where + ": the hinted " + hinted + "() is missing");
            List<String> expected = new ArrayList<>();
            c.getAsJsonArray("values").forEach(v -> expected.add(v.getAsString()));
            List<String> actual = new ArrayList<>();
            for (Object k : nested.getEnumConstants()) {
                if (!((Enum<?>) k).name().equals(UNKNOWN)) {
                    actual.add(value(k));
                    assertEquals(value(k), ((Enum<?>) k).name(), where);
                }
            }
            assertEquals(expected, actual, where);

            JsonObject body = new JsonObject();
            if (list) {
                JsonArray values = new JsonArray();
                values.add(TEST_VALUE);
                body.add(property, values);
            } else {
                body.addProperty(property, TEST_VALUE);
            }
            Object read = type.getMethod("fromJson", String.class).invoke(null, body.toString());
            String getter = "get" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
            Object got = type.getMethod(getter).invoke(read);
            assertEquals(UNKNOWN, ((Enum<?>) (list ? ((Collection<?>) got).iterator().next() : got)).name(), where);
            Object raw = type.getMethod(getter + (list ? "RawValues" : "RawValue")).invoke(read);
            assertEquals(list ? List.of(TEST_VALUE) : TEST_VALUE, raw, where);
            assertEquals(body.get(property), JsonParser.parseString((String) type.getMethod("toJson").invoke(read))
                .getAsJsonObject().get(property), where);
            checked++;
        }
        int modelSites = 0;
        for (JsonElement e : table.getAsJsonArray("compatFields")) {
            if (!e.getAsJsonObject().get("schema").isJsonNull()) {
                modelSites++;
            }
        }
        assertEquals(modelSites, checked);
        assertTrue(checked > 0, "no compat field on a model");
    }

    // Public sources and docs name no api-spec pull request (they are internal).
    @Test
    void noPublicSourceOrDocNamesAnApiSpecPullRequest() throws Exception {
        List<String> found = new ArrayList<>();
        // The roots the public export ships. The merged definition copies, which stay in the private
        // repository, have their own check there.
        for (String root : new String[] {"src/main/java", "docs", "README.md"}) {
            Path start = Paths.get(root);
            // Run from the module root; a missing root means the test ran elsewhere, which must not pass.
            assertTrue(Files.exists(start), root + " not found from " + Paths.get("").toAbsolutePath());
            try (Stream<Path> files = Files.walk(start)) {
                for (Path f : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                    if (new String(Files.readAllBytes(f), StandardCharsets.UTF_8).contains("api-spec #")) {
                        found.add(f.toString());
                    }
                }
            }
        }
        assertEquals(List.of(), found);
    }

    // The scenario request's network keeps its 3.0 nested enum after api-spec moved it to a named
    // schema, and bridges to NetworkCode like the other upper-case network fields.
    @Test
    void theScenarioRequestNetworkKeepsItsReleasedNestedEnum() {
        SimulateTransactionScenarioRequest r = new SimulateTransactionScenarioRequest()
            .network(SimulateTransactionScenarioRequest.NetworkEnum.VISA);
        assertSame(NetworkCode.VISA, r.network());
        assertFalse(Files.exists(MODELS.resolve("SimulationNetwork.java")));
    }
}
