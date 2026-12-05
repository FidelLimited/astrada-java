/*
 * Recipe 15: spend over a date range, by subaccount and by card.
 *
 * Totals per currency, never added across currencies, with settled spend and pending spend
 * kept apart. Amounts are the card's billing amounts (`cardholderBilling*`, in
 * `cardholderBillingCurrency`): what the cardholder's statement shows, whatever currency the
 * merchant charged in.
 *
 * Which transactions count, and why (from the transaction schema and the use-cases guide):
 * - Settled spend is each transaction's `cardholderBillingSettledAmount`. Astrada keeps that amount
 *   up to date as clearings, reversals and refunds arrive, so adding it up nets them: a refund
 *   counts against spend, and a reversed hold counts nothing. A `SETTLED` transaction is final.
 * - Pending spend is the `cardholderBillingHoldAmount` of `PENDING` transactions only: money on
 *   hold, not yet charged, kept apart because it can still change or go away. A pending refund
 *   holds a negative amount, so it lowers pending spend.
 * - `DECLINED` transactions count nothing. `VOIDED` ones count nothing now (their hold is released),
 *   but VOIDED is not final: a clearing can still arrive and move the transaction to SETTLED,
 *   so run the report again later rather than treating a past one as closed.
 * - A status newer than this code counts its settled amount, like any other non-declined one.
 *
 * Filters: the transaction list filters by `subaccountId` and `cardId` (used here), and sorts by
 * `createdAt` (`order`), but has no date filter. So the date range is applied here, to
 * `transactionOccurrenceDate` (the network's date of the transaction; Mastercard sends its
 * settlement date, which can be a day after the purchase), and the reading stops once
 * transactions were created more than `lookbackDays` before `from`, newest first. A transaction can
 * be created before its occurrence date (an authorization that settles later), so keep a margin;
 * pass a null `lookbackDays` to read every transaction.
 *
 * Money: the SDK reads amounts as BigDecimal, and they are added as BigDecimal; the totals are exact.
 *
 * Scopes: transactions:read.
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe15SpendBySubaccountAndCard
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), ASTRADA_SUBACCOUNT_IDS (comma-separated),
 *          SPEND_FROM and SPEND_TO (YYYY-MM-DD, both days included).
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Transaction;
import co.astrada.client.resources.ListTransactionsRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

public final class Recipe15SpendBySubaccountAndCard {
    private Recipe15SpendBySubaccountAndCard() {}

    // cookbook:start report-types
    /** The spend of one group in one currency. */
    public static final class SpendTotals {
        public BigDecimal settled = BigDecimal.ZERO;
        /** Pending spend: holds of PENDING transactions. */
        public BigDecimal pending = BigDecimal.ZERO;
        /** The transactions counted. */
        public int transactions;

        @Override
        public String toString() {
            return "settled " + settled.toPlainString() + " pending " + pending.toPlainString() + " (" + transactions + " transactions)";
        }
    }

    /** Group id, then currency. Bank-sourced transactions with no card are under NO_CARD in byCard. */
    public static final class SpendReport {
        public final Map<String, Map<String, SpendTotals>> bySubaccount = new TreeMap<>();
        public final Map<String, Map<String, SpendTotals>> byCard = new TreeMap<>();
    }

    public static final String NO_CARD = "no-card";

    // cookbook:end report-types
    // cookbook:start totals
    static BigDecimal orZero(BigDecimal amount) {
        return Objects.requireNonNullElse(amount, BigDecimal.ZERO);
    }

    static void add(Map<String, SpendTotals> group, Transaction transaction) {
        SpendTotals totals = group.computeIfAbsent(transaction.getCardholderBillingCurrency(), c -> new SpendTotals());
        // A missing amount counts as zero, so one incomplete transaction cannot stop the report.
        totals.settled = totals.settled.add(orZero(transaction.getCardholderBillingSettledAmount()));
        if ("PENDING".equals(transaction.getStatusRawValue())) {
            totals.pending = totals.pending.add(orZero(transaction.getCardholderBillingHoldAmount()));
        }
        totals.transactions++;
    }

    // cookbook:end totals
    // cookbook:start spend-report
    /**
     * Spend of each subaccount, and of each card in them, from {@code from} to {@code to} (both
     * included). {@code cardId} (or null) keeps one card's transactions (the list's cardId filter).
     */
    public static SpendReport spendReport(ApiClient client, List<UUID> subaccountIds, LocalDate from, LocalDate to,
            UUID cardId, Integer lookbackDays) {
        OffsetDateTime stopBefore = lookbackDays == null ? null : from.atStartOfDay().atOffset(ZoneOffset.UTC).minusDays(lookbackDays);
        SpendReport report = new SpendReport();
        for (UUID subaccountId : subaccountIds) {
            Map<String, SpendTotals> bySubaccount = report.bySubaccount.computeIfAbsent(subaccountId.toString(), id -> new TreeMap<>());
            ListTransactionsRequest.Builder request = ListTransactionsRequest.builder()
                    .subaccountId(subaccountId).order("desc").limit(100);
            if (cardId != null) {
                request.cardId(cardId);
            }
            for (Transaction transaction : client.transactions().listAll(request.build())) {
                if (stopBefore != null && transaction.getCreatedAt().isBefore(stopBefore)) {
                    break; // stops reading pages
                }
                LocalDate day = transaction.getTransactionOccurrenceDate() != null ? transaction.getTransactionOccurrenceDate()
                        : transaction.getCreatedAt().toLocalDate();
                if (day.isBefore(from) || day.isAfter(to)) {
                    continue;
                }
                if ("DECLINED".equals(transaction.getStatusRawValue())) {
                    continue;
                }
                add(bySubaccount, transaction);
                String card = transaction.getCardId() == null ? NO_CARD : transaction.getCardId().toString();
                add(report.byCard.computeIfAbsent(card, id -> new TreeMap<>()), transaction);
            }
        }
        return report;
    }
    // cookbook:end spend-report

    static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Set " + name);
        }
        return value;
    }

    static ApiClient clientFromEnv() {
        String environment = System.getenv().getOrDefault("ASTRADA_ENVIRONMENT", "sandbox");
        if (!environment.equals("sandbox") && !environment.equals("production")) {
            throw new IllegalStateException("ASTRADA_ENVIRONMENT must be sandbox or production");
        }
        return Astrada.builder()
                .environment(environment.equals("sandbox") ? Environment.SANDBOX : Environment.PRODUCTION)
                .credentials(requireEnv("ASTRADA_ACCOUNT_ID"), requireEnv("ASTRADA_CLIENT_ID"), requireEnv("ASTRADA_CLIENT_SECRET"))
                .build();
    }

    public static void main(String[] args) {
        List<UUID> subaccountIds = Arrays.stream(requireEnv("ASTRADA_SUBACCOUNT_IDS").split(",")).map(UUID::fromString)
                .collect(java.util.stream.Collectors.toList());
        SpendReport report = spendReport(clientFromEnv(), subaccountIds, LocalDate.parse(requireEnv("SPEND_FROM")),
                LocalDate.parse(requireEnv("SPEND_TO")), null, 31);
        report.bySubaccount.forEach((id, currencies) -> currencies.forEach((currency, totals) ->
                System.out.println("subaccount " + id + " " + currency + " " + totals)));
        report.byCard.forEach((id, currencies) -> currencies.forEach((currency, totals) ->
                System.out.println("card " + id + " " + currency + " " + totals)));
    }
}
