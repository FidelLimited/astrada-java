package co.astrada.client.resources;

import co.astrada.client.model.Card;
import co.astrada.client.model.CardEmbedded;
import co.astrada.client.model.CardSubscription;
import co.astrada.client.model.CardSubscriptionEmbedded;
import co.astrada.client.model.Cardholder;
import co.astrada.client.model.Transaction;
import co.astrada.client.model.TransactionEmbedded;
import java.util.Objects;
import java.util.Optional;

/**
 * The related resources a get or list call returned because it asked for them with
 * {@code expand}, without reading {@code _embedded}. Hand-written; not generated.
 *
 * <pre>{@code
 * Transaction t = client.transactions().get(GetTransactionRequest.builder()
 *     .transactionId(id).expand("card", "cardholder").build());
 * Optional<Card> card = Expanded.of(t).getCard();
 * }</pre>
 *
 * <p>Each getter is empty when that key was not asked for in {@code expand}, or when the related
 * resource no longer exists (for example a card whose subscriptions were all deleted). Each
 * expanded resource needs its own read scope ({@code cards:read} for a card, and so on).
 * {@code getEmbedded()} on the resource still gives the raw {@code _embedded}.
 */
public final class Expanded {
    private Expanded() {}

    /** A transaction's expanded card, card subscription and cardholder. */
    public static ForTransaction of(Transaction transaction) {
        Objects.requireNonNull(transaction, "transaction");
        return new ForTransaction(transaction.getEmbedded());
    }

    /** A card subscription's expanded card and cardholder. */
    public static ForCardSubscription of(CardSubscription cardSubscription) {
        Objects.requireNonNull(cardSubscription, "cardSubscription");
        return new ForCardSubscription(cardSubscription.getEmbedded());
    }

    /** A card's expanded cardholder. */
    public static ForCard of(Card card) {
        Objects.requireNonNull(card, "card");
        return new ForCard(card.getEmbedded());
    }

    /** What {@code expand} added to a transaction ({@code card}, {@code cardSubscription}, {@code cardholder}). */
    public static final class ForTransaction {
        private final TransactionEmbedded embedded;

        private ForTransaction(TransactionEmbedded embedded) {
            this.embedded = embedded;
        }

        /** The transaction's card, as {@code client.cards().get(cardId)} returns it. */
        public Optional<Card> getCard() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCard());
        }

        /** The transaction's card subscription, as {@code client.cardSubscriptions().get(id)} returns it. */
        public Optional<CardSubscription> getCardSubscription() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCardSubscription());
        }

        /**
         * The card's cardholder; its {@code corporate} is the value in effect on the transaction's
         * date, every other field is current.
         */
        public Optional<Cardholder> getCardholder() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCardholder());
        }
    }

    /** What {@code expand} added to a card subscription ({@code card}, {@code cardholder}). */
    public static final class ForCardSubscription {
        private final CardSubscriptionEmbedded embedded;

        private ForCardSubscription(CardSubscriptionEmbedded embedded) {
            this.embedded = embedded;
        }

        /** The subscription's card, as {@code client.cards().get(cardId)} returns it. */
        public Optional<Card> getCard() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCard());
        }

        /** The card's cardholder, as {@code client.cards().getCardholder(cardId)} returns it. */
        public Optional<Cardholder> getCardholder() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCardholder());
        }
    }

    /** What {@code expand} added to a card ({@code cardholder}). */
    public static final class ForCard {
        private final CardEmbedded embedded;

        private ForCard(CardEmbedded embedded) {
            this.embedded = embedded;
        }

        /** The card's cardholder, as {@code client.cards().getCardholder(cardId)} returns it. */
        public Optional<Cardholder> getCardholder() {
            return embedded == null ? Optional.empty() : Optional.ofNullable(embedded.getCardholder());
        }
    }
}
