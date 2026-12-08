/*
 * Recipe 5: list a subaccount's cards with their current state.
 *
 * A card's state lives on its card subscription (active, pending, deactivated, expired, ...). A
 * card enrolled more than once has more than one subscription, so this reads every subscription
 * of the subaccount with its card embedded (one list, no call per card) and keeps one per card:
 * an active one first, then a pending one, else the newest.
 *
 * Scopes: card-subscriptions:read, and cards:read for the embedded card.
 * Environment: sandbox or production.
 *
 * Run it:  java co.astrada.examples.Recipe05ListCardsWithState
 * Needs:   ASTRADA_ACCOUNT_ID, ASTRADA_CLIENT_ID, ASTRADA_CLIENT_SECRET, ASTRADA_ENVIRONMENT
 *          (sandbox or production, default sandbox), ASTRADA_SUBACCOUNT_ID.
 */
package co.astrada.examples;

import co.astrada.client.ApiClient;
import co.astrada.client.Astrada;
import co.astrada.client.Environment;
import co.astrada.client.model.Card;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.resources.Expanded;
import co.astrada.client.resources.ListCardSubscriptionsRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Recipe05ListCardsWithState {
    private Recipe05ListCardsWithState() {}

    // cookbook:start ranking
    /** One card, as your page shows it. */
    public static final class CardRow {
        public final UUID cardId;
        /** Null when the subscription's card is missing or was deleted ({@code Expanded.of(subscription).getCard()} is then empty). */
        public final String last4;
        public final String network;
        public final String expiry;
        public final String state;
        public final UUID subscriptionId;
        public final String enrolledAt;

        CardRow(UUID cardId, String last4, String network, String expiry, String state, UUID subscriptionId, String enrolledAt) {
            this.cardId = cardId;
            this.last4 = last4;
            this.network = network;
            this.expiry = expiry;
            this.state = state;
            this.subscriptionId = subscriptionId;
            this.enrolledAt = enrolledAt;
        }

        @Override
        public String toString() {
            return cardId + " " + last4 + " " + network + " " + expiry + " " + state + " " + subscriptionId + " " + enrolledAt;
        }
    }

    /** Higher wins when a card has several subscriptions. Other states, and states newer than this code, rank 0. */
    static int rank(String state) {
        if ("active".equals(state)) {
            return 2;
        }
        if ("pending".equals(state)) {
            return 1;
        }
        return 0;
    }

    static boolean better(CardSubscription candidate, CardSubscription current) {
        int byState = rank(candidate.getStateRawValue()) - rank(current.getStateRawValue());
        if (byState != 0) {
            return byState > 0;
        }
        return candidate.getCreatedAt().isAfter(current.getCreatedAt());
    }

    // cookbook:end ranking
    // cookbook:start cards-with-state
    /** Every card of the subaccount with the state of its current subscription. */
    public static List<CardRow> cardsWithState(ApiClient client, UUID subaccountId) {
        Map<UUID, CardSubscription> byCard = new LinkedHashMap<>();
        for (CardSubscription subscription : client.cardSubscriptions().listAll(ListCardSubscriptionsRequest.builder()
                .subaccountId(subaccountId).expand("card").limit(100).build())) {
            CardSubscription current = byCard.get(subscription.getCardId());
            if (current == null || better(subscription, current)) {
                byCard.put(subscription.getCardId(), subscription);
            }
        }
        List<CardRow> rows = new ArrayList<>();
        for (CardSubscription subscription : byCard.values()) {
            Card card = Expanded.of(subscription).getCard().orElse(null);
            rows.add(new CardRow(
                    subscription.getCardId(),
                    card == null ? null : card.getLast4digits(),
                    card == null || card.getNetwork() == null ? null : card.getNetwork().getValue(),
                    card == null ? null : String.format("%02d/%d", card.getExpiryMonth(), card.getExpiryYear()),
                    subscription.getStateRawValue(),
                    subscription.getId(),
                    subscription.getCreatedAt().toString()));
        }
        return rows;
    }
    // cookbook:end cards-with-state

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
        for (CardRow row : cardsWithState(clientFromEnv(), UUID.fromString(requireEnv("ASTRADA_SUBACCOUNT_ID")))) {
            System.out.println(row);
        }
    }
}
