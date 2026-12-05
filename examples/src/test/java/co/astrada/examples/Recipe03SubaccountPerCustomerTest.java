package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;

import co.astrada.examples.Recipe03SubaccountPerCustomer.CustomerDirectory;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Recipe03SubaccountPerCustomerTest {
    static final UUID SUBACCOUNT = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-0000000000a2");
    static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-0000000000a3");

    static final class Directory implements CustomerDirectory {
        final Map<String, UUID> mapping = new HashMap<>();
        final List<String> log = new ArrayList<>();
        @Override public UUID subaccountFor(String customerReference) { return mapping.get(customerReference); }
        @Override public void saveSubaccount(String customerReference, UUID subaccountId) {
            log.add("save " + customerReference + " " + subaccountId);
            mapping.put(customerReference, subaccountId);
        }
    }

    static JsonObject subaccount(UUID id, String name) {
        JsonObject s = MockApi.recorded("GET_subaccounts.200.json").getAsJsonObject("_embedded").getAsJsonArray("subaccounts").get(0).getAsJsonObject();
        s.addProperty("id", id.toString());
        s.addProperty("name", name);
        s.add("_links", MockApi.json("{\"self\":{\"href\":\"/subaccounts/" + id + "\"}}"));
        return s;
    }

    @Test
    void aSavedCustomerMakesNoCall() {
        try (MockApi mock = new MockApi()) {
            Directory directory = new Directory();
            directory.mapping.put("northwind-travel", SUBACCOUNT);
            assertEquals(SUBACCOUNT, Recipe03SubaccountPerCustomer.subaccountForCustomer(mock.client, directory, "northwind-travel", id -> { }));
            assertEquals(List.of(), mock.calls());
        }
    }

    @Test
    void aNewCustomerIsCreatedPreparedThenSaved() {
        try (MockApi mock = new MockApi()) {
            mock.answer("GET", "/subaccounts", 200, MockApi.page("subaccounts", List.of(subaccount(THIRD, "fabrikam")), "/subaccounts?limit=50&cursor=next"));
            mock.answer("GET", "/subaccounts", "cursor", "next", 200, MockApi.page("subaccounts", List.of(subaccount(OTHER, "contoso-ltd")), null));
            mock.answer("POST", "/subaccounts", 201, subaccount(SUBACCOUNT, "northwind-travel"));
            Directory directory = new Directory();
            UUID found = Recipe03SubaccountPerCustomer.subaccountForCustomer(mock.client, directory, "northwind-travel",
                    id -> directory.log.add("prepare " + id));
            assertEquals(SUBACCOUNT, found);
            assertEquals(List.of("login", "GET /subaccounts", "GET /subaccounts", "POST /subaccounts"), mock.calls());
            assertEquals("50", MockApi.query(mock.apiRequests().get(0), "limit"));
            assertEquals(MockApi.json("{\"name\":\"northwind-travel\",\"configurations\":{\"VISA\":{\"countries\":\"*\"},"
                    + "\"MASTERCARD\":{\"countries\":\"*\"}}}"),
                    MockApi.json(mock.apiRequests().get(2).getBodyAsString()));
            // The webhook (prepare) comes before the save, so a saved subaccount always has one.
            assertEquals(List.of("prepare " + SUBACCOUNT, "save northwind-travel " + SUBACCOUNT), directory.log);
        }
    }

    @Test
    void madeBeforeButNotSavedIsFoundByName() {
        try (MockApi mock = new MockApi()) {
            mock.answer("GET", "/subaccounts", 200, MockApi.page("subaccounts", List.of(subaccount(SUBACCOUNT, "northwind-travel")), "/subaccounts?cursor=more"));
            Directory directory = new Directory();
            assertEquals(SUBACCOUNT, Recipe03SubaccountPerCustomer.subaccountForCustomer(mock.client, directory, "northwind-travel",
                    id -> directory.log.add("prepare " + id)));
            assertEquals(List.of("login", "GET /subaccounts"), mock.calls());
            assertEquals(List.of("prepare " + SUBACCOUNT, "save northwind-travel " + SUBACCOUNT), directory.log);
        }
    }
}
