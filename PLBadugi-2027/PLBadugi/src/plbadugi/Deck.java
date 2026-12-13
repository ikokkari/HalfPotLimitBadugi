package plbadugi;

import java.util.*;

/**
 * A deck of cards that deals each card in constant time by drawing it from a random position among the
 * remaining cards. Agents may create decks of their own, for example to simulate draws in Monte Carlo
 * estimates, but a deck can never change the cards of a hand given out by the framework.
 * @author Ilkka Kokkarinen
 */
public final class Deck {

    private final Random rng;
    private final Card[] cards;
    private final int size;
    private int remaining;

    /**
     * Creates a full deck of 52 cards.
     * @param rng The random number generator used to draw the cards.
     */
    public Deck(Random rng) { this(rng, List.of()); }

    /**
     * Creates a deck that contains all cards except the excluded ones, such as the cards in your own hand.
     * @param rng The random number generator used to draw the cards.
     * @param excluded The cards that are not in this deck.
     */
    public Deck(Random rng, Collection<Card> excluded) {
        this.rng = rng;
        Set<Card> ex = new HashSet<>(excluded);
        List<Card> list = new ArrayList<>(52);
        for(int i = 0; i < 52; i++) {
            if(!ex.contains(Card.of(i))) { list.add(Card.of(i)); }
        }
        this.cards = list.toArray(new Card[0]);
        this.size = this.remaining = cards.length;
    }

    /**
     * Draws one random card from the remaining cards of this deck.
     * @return The card that was drawn.
     */
    public Card drawCard() {
        if(remaining < 1) { throw new IllegalStateException("Trying to draw a card from an empty deck."); }
        int idx = rng.nextInt(remaining);
        Card result = cards[idx];
        cards[idx] = cards[--remaining];
        cards[remaining] = result;
        return result;
    }

    /**
     * Draws a four-card hand from this deck.
     * @return The hand that was drawn.
     */
    public PLBadugiHand drawHand() {
        return new PLBadugiHand(List.of(drawCard(), drawCard(), drawCard(), drawCard()));
    }

    /** @return The number of cards remaining in this deck. */
    public int cardsRemaining() { return remaining; }

    /** Puts all drawn cards back into this deck. */
    public void restore() { remaining = size; }
}
