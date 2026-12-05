package co.astrada.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.astrada.examples.Recipe15SpendBySubaccountAndCard.SpendReport;
import co.astrada.examples.Recipe15SpendBySubaccountAndCard.SpendTotals;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Recipe15SpendBySubaccountAndCardTest {
    static final UUID SUBACCOUNT = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-0000000000a2");
    static final String CARD_1 = "00000000-0000-4000-8000-000000000c01";
    static final String CARD_2 = "00000000-0000-4000-8000-000000000c02";
    static final LocalDate FROM = LocalDate.parse("2026-11-01");
    static final LocalDate TO = LocalDate.parse("2026-11-30");
    static int seq;

    /** The recorded transaction with these fields; values are JSON text ("12.5", "\"USD\"", "null"). */
    static JsonObject spend(String... fields) {
        JsonObject t = MockApi.recorded("GET_transactions_id.200.json");
        t.remove("_embedded");
        seq++;
        t.addProperty("id", String.format("00000000-0000-4000-8000-0000000002%02d", seq));
        t.addProperty("subaccountId", SUBACCOUNT.toString());
        t.addProperty("cardId", CARD_1);
        t.addProperty("status", "SETTLED");
        t.addProperty("cardholderBillingCurrency", "USD");
        t.addProperty("cardholderBillingSettledAmount", 0);
        t.addProperty("cardholderBillingHoldAmount", 0);
        t.addProperty("transactionOccurrenceDate", "2026-11-10");
        t.addProperty("createdAt", "2026-11-10T12:00:00.000Z");
        for (int i = 0; i < fields.length; i += 2) {
            t.add(fields[i], fields[i + 1].equals("null") ? JsonNull.INSTANCE : com.google.gson.JsonParser.parseString(fields[i + 1]));
        }
        return t;
    }

    static void pages(MockApi mock, UUID subaccountId, List<List<JsonObject>> pages) {
        for (int i = 0; i < pages.size(); i++) {
            String next = i + 1 < pages.size() ? "/transactions?subaccountId=" + subaccountId + "&cursor=" + (i + 1) : null;
            JsonObject body = MockApi.page("transactions", pages.get(i), next);
            if (i == 0) {
                mock.answer("GET", "/transactions", "subaccountId", subaccountId.toString(), 200, body);
            } else {
                mock.answer("GET", "/transactions", "cursor", String.valueOf(i), 200, body);
            }
        }
    }

    static void assertTotals(String settled, String pending, int count, SpendTotals totals) {
        assertEquals(0, new BigDecimal(settled).compareTo(totals.settled), "settled " + totals.settled);
        assertEquals(0, new BigDecimal(pending).compareTo(totals.pending), "pending " + totals.pending);
        assertEquals(count, totals.transactions);
    }

    @Test
    void totalsPerCurrencyRefundsNettedPendingApart() {
        try (MockApi mock = new MockApi()) {
            pages(mock, SUBACCOUNT, List.of(
                    List.of(spend("cardholderBillingSettledAmount", "0.1"),
                            spend("cardholderBillingSettledAmount", "0.2"),
                            spend("cardholderBillingSettledAmount", "45", "cardId", "\"" + CARD_2 + "\""),
                            spend("cardholderBillingSettledAmount", "-5.5", "transactionType", "\"CREDIT_01\""), // a refund
                            spend("status", "\"PENDING\"", "cardholderBillingHoldAmount", "20"),
                            spend("status", "\"PENDING\"", "cardholderBillingSettledAmount", "10", "cardholderBillingHoldAmount", "2.5")),
                    List.of(spend("status", "\"PENDING\"", "cardholderBillingHoldAmount", "-3", "transactionType", "\"CREDIT_01\""),
                            spend("status", "\"DECLINED\"", "cardholderBillingHoldAmount", "99", "cardholderBillingSettledAmount", "99"),
                            spend("status", "\"VOIDED\""),
                            spend("cardholderBillingCurrency", "\"EUR\"", "cardholderBillingSettledAmount", "7.77"),
                            spend("cardholderBillingSettledAmount", "1000", "transactionOccurrenceDate", "\"2026-12-01\""), // after the range
                            spend("cardholderBillingSettledAmount", "3", "transactionOccurrenceDate", "null", "createdAt", "\"2026-11-03T08:00:00.000Z\""),
                            spend("cardholderBillingSettledAmount", "8", "cardId", "null", "network", "\"OPEN_BANKING\""))));
            mock.answer("GET", "/transactions", "subaccountId", OTHER.toString(), 200, MockApi.page("transactions", List.of(
                    spend("subaccountId", "\"" + OTHER + "\"", "cardholderBillingCurrency", "\"JPY\"",
                            "cardholderBillingSettledAmount", "1200", "cardId", "\"" + CARD_2 + "\"")), null));

            SpendReport report = Recipe15SpendBySubaccountAndCard.spendReport(mock.client, List.of(SUBACCOUNT, OTHER), FROM, TO, null, 31);

            Map<String, SpendTotals> sub = report.bySubaccount.get(SUBACCOUNT.toString());
            assertEquals(2, sub.size());
            assertTotals("60.8", "19.5", 10, sub.get("USD"));
            assertTotals("7.77", "0", 1, sub.get("EUR"));
            assertTotals("1200", "0", 1, report.bySubaccount.get(OTHER.toString()).get("JPY"));
            assertTotals("45", "0", 1, report.byCard.get(CARD_2).get("USD"));
            assertTotals("1200", "0", 1, report.byCard.get(CARD_2).get("JPY"));
            assertTotals("8", "0", 1, report.byCard.get(Recipe15SpendBySubaccountAndCard.NO_CARD).get("USD"));
            assertEquals(List.of("login", "GET /transactions", "GET /transactions", "GET /transactions"), mock.calls());
            assertEquals(SUBACCOUNT.toString(), MockApi.query(mock.apiRequests().get(0), "subaccountId"));
            assertEquals("desc", MockApi.query(mock.apiRequests().get(0), "order"));
            assertEquals("100", MockApi.query(mock.apiRequests().get(0), "limit"));
            assertNull(MockApi.query(mock.apiRequests().get(0), "cardId"));
            assertEquals(OTHER.toString(), MockApi.query(mock.apiRequests().get(2), "subaccountId"));
        }
    }

    @Test
    void aPendingTransactionWithNoSettledAmountYetCountsAsZeroSettled() {
        try (MockApi mock = new MockApi()) {
            pages(mock, SUBACCOUNT, List.of(List.of(
                    spend("status", "\"PENDING\"", "cardholderBillingSettledAmount", "null", "cardholderBillingHoldAmount", "20"),
                    spend("status", "\"PENDING\"", "cardholderBillingSettledAmount", "5", "cardholderBillingHoldAmount", "null"))));
            SpendReport report = Recipe15SpendBySubaccountAndCard.spendReport(mock.client, List.of(SUBACCOUNT), FROM, TO, null, 31);
            assertTotals("5", "20", 2, report.bySubaccount.get(SUBACCOUNT.toString()).get("USD"));
        }
    }

    @Test
    void stopsAtTheLookbackAndSendsTheCardFilter() {
        List<List<JsonObject>> two = List.of(
                List.of(spend("cardholderBillingSettledAmount", "1", "createdAt", "\"2026-11-05T00:00:00.000Z\""),
                        spend("cardholderBillingSettledAmount", "2", "createdAt", "\"2026-09-15T00:00:00.000Z\"",
                                "transactionOccurrenceDate", "\"2026-09-15\"")),
                List.of(spend("cardholderBillingSettledAmount", "4")));
        try (MockApi mock = new MockApi()) {
            pages(mock, SUBACCOUNT, two);
            SpendReport report = Recipe15SpendBySubaccountAndCard.spendReport(mock.client, List.of(SUBACCOUNT), FROM, TO,
                    UUID.fromString(CARD_1), 31);
            assertTotals("1", "0", 1, report.bySubaccount.get(SUBACCOUNT.toString()).get("USD"));
            assertEquals(List.of("login", "GET /transactions"), mock.calls(), "no page after the look-back is read");
            assertEquals(CARD_1, MockApi.query(mock.apiRequests().get(0), "cardId"));
        }
        try (MockApi mock = new MockApi()) {
            pages(mock, SUBACCOUNT, two);
            SpendReport everything = Recipe15SpendBySubaccountAndCard.spendReport(mock.client, List.of(SUBACCOUNT), FROM, TO, null, null);
            assertTotals("5", "0", 2, everything.bySubaccount.get(SUBACCOUNT.toString()).get("USD"));
            assertEquals(List.of("login", "GET /transactions", "GET /transactions"), mock.calls());
        }
    }
}
