/*
 * Recipe 3: give each of your customers their own subaccount.
 *
 * Cards, transactions and webhooks belong to a subaccount, so one subaccount per end customer
 * keeps each customer's data apart. This finds the customer's subaccount, or makes it on first
 * use, and can be called again and again with the same customer: it never makes a second one.
 *
 * How it stays at one subaccount per customer:
 * - Your database maps your customer reference to the subaccount id. That is checked first.
 * - The subaccount's name is your customer reference. If a run made the subaccount but stopped
 *   before saving the mapping, the next run finds it by name instead of making another. The
 *   subaccount list has no name filter, so that search reads every subaccount: it runs only
 *   when the mapping is missing.
 * - The mapping is saved last, after `prepare` (register the webhook there: recipe 2), so a
 *   subaccount in your database always has its webhook.
 * - Two calls for the same new customer at the same moment could each make one. Hold a lock on
 *   the customer in your database around this call (a row lock, or a unique pending row).
 *
 * Astrada checks access per account, not per subaccount: your API client can read every
 * subaccount. Before you act for a signed-in user, check in your own database that the
 * subaccount is theirs (recipe 4 does).
 *
 * Scopes: subaccounts:read, subaccounts:write (and webhooks:read, webhooks:write for recipe 2).
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe03SubaccountPerCustomer
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), CUSTOMER_REFERENCE (your own id for the
 *          customer, such as northwind-travel).
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.CreateSubaccountConfigurations;
import co.astrada.client.model.CreateSubaccountConfigurationsMASTERCARD;
import co.astrada.client.model.CreateSubaccountConfigurationsVISA;
import co.astrada.client.model.Subaccount;
import co.astrada.client.model.SubaccountCreateParams;
import co.astrada.client.resources.ListSubaccountsRequest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class Recipe03SubaccountPerCustomer {
    private Recipe03SubaccountPerCustomer() {}

    // cookbook:start directory
    /** Your table of customer reference to subaccount id. */
    public interface CustomerDirectory {
        UUID subaccountFor(String customerReference);

        void saveSubaccount(String customerReference, UUID subaccountId);
    }

    // cookbook:end directory
    // cookbook:start subaccount-for-customer
    /** Returns the customer's subaccount id, making the subaccount the first time. */
    public static UUID subaccountForCustomer(ApiClient client, CustomerDirectory directory, String customerReference,
            Consumer<UUID> prepare) {
        UUID saved = directory.subaccountFor(customerReference);
        if (saved != null) {
            return saved;
        }

        // Not in your database: an earlier run may have made it and stopped before saving.
        Subaccount subaccount = null;
        for (Subaccount candidate : client.subaccounts().listAll(ListSubaccountsRequest.builder().limit(50).build())) {
            if (customerReference.equals(candidate.getName())) {
                subaccount = candidate;
                break; // stops reading pages
            }
        }

        if (subaccount == null) {
            // The SDK retries this create under one Idempotency-Key, so a lost answer does not make two.
            subaccount = client.subaccounts().create(new SubaccountCreateParams()
                    .name(customerReference)
                    // "*" takes every country your account is set up for on that network. List only
                    // the networks your account has: add
                    // .AMEX(new CreateSubaccountConfigurationsAMEX().countries("*")) if Amex is set up for it.
                    .configurations(new CreateSubaccountConfigurations()
                            .VISA(new CreateSubaccountConfigurationsVISA().countries("*"))
                            .MASTERCARD(new CreateSubaccountConfigurationsMASTERCARD().countries("*"))));
        }

        prepare.accept(subaccount.getId());
        directory.saveSubaccount(customerReference, subaccount.getId());
        return subaccount.getId();
    }
    // cookbook:end subaccount-for-customer

    /** In memory for the demo: a second run finds the subaccount by name. Use your database. */
    static final class DemoDirectory implements CustomerDirectory {
        private final Map<String, UUID> mapping = new HashMap<>();

        @Override
        public UUID subaccountFor(String customerReference) {
            return mapping.get(customerReference);
        }

        @Override
        public void saveSubaccount(String customerReference, UUID subaccountId) {
            mapping.put(customerReference, subaccountId);
        }
    }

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
        UUID subaccountId = subaccountForCustomer(clientFromEnv(), new DemoDirectory(), requireEnv("CUSTOMER_REFERENCE"),
                created -> System.out.println("register the webhook for " + created + " here (recipe 2: ensureWebhook)"));
        System.out.println("subaccount " + subaccountId);
    }
}
