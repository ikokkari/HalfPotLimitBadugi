package plbadugi;

import java.util.*;

/**
 * An immutable four-card badugi hand. Agents receive hands from the framework, and may also
 * create hands of their own to evaluate hypothetical situations.
 * @author Ilkka Kokkarinen
 */
public final class PLBadugiHand implements Comparable<PLBadugiHand> {

    private final List<Card> allCards;      // all four cards, highest rank first
    private final List<Card> activeCards;   // the best badugi in this hand, highest rank first
    private final List<Card> inactiveCards; // the rest of the cards
    private final int score;                // higher score means better hand

    /**
     * Creates a hand from the given four distinct cards.
     * @param cards The cards of this hand.
     */
    public PLBadugiHand(List<Card> cards) {
        if(cards.size() != 4 || new HashSet<>(cards).size() != 4) {
            throw new IllegalArgumentException("A badugi hand needs four distinct cards, got " + cards);
        }
        List<Card> sorted = new ArrayList<>(cards);
        Collections.sort(sorted);
        this.allCards = List.copyOf(sorted);
        int[] idx = new int[4];
        for(int i = 0; i < 4; i++) { idx[i] = sorted.get(i).index(); }
        int best = bestSubset(idx[0], idx[1], idx[2], idx[3]);
        this.score = best >>> 4;
        List<Card> active = new ArrayList<>(4), inactive = new ArrayList<>(4);
        for(int i = 0; i < 4; i++) {
            if((best & (1 << i)) != 0) { active.add(sorted.get(i)); } else { inactive.add(sorted.get(i)); }
        }
        this.activeCards = List.copyOf(active);
        this.inactiveCards = List.copyOf(inactive);
    }

    /**
     * Creates a hand from its string representation of four two-character cards, for example "as2d3h4c".
     * @param cards The string representation of the hand.
     * @return The hand.
     */
    public static PLBadugiHand of(String cards) {
        if(cards.length() != 8) {
            throw new IllegalArgumentException(cards + " does not consist of four cards");
        }
        List<Card> list = new ArrayList<>(4);
        for(int i = 0; i < 4; i++) { list.add(Card.from(cards.substring(2 * i, 2 * i + 2))); }
        return new PLBadugiHand(list);
    }

    /**
     * Returns a new hand where the given cards have been replaced with cards drawn from the deck.
     * Only the framework can call this method.
     */
    PLBadugiHand withReplaced(List<Card> toReplace, Deck deck) {
        List<Card> cards = new ArrayList<>(allCards);
        for(Card c: toReplace) {
            cards.set(cards.indexOf(c), deck.drawCard());
        }
        return new PLBadugiHand(cards);
    }

    /** @return All four cards of this hand, highest rank first. */
    public List<Card> getAllCards() { return allCards; }

    /** @return The cards that form the best badugi in this hand, highest rank first. */
    public List<Card> getActiveCards() { return activeCards; }

    /** @return The cards of this hand that are not part of its best badugi. */
    public List<Card> getInactiveCards() { return inactiveCards; }

    /** @return The ranks of the active cards, highest rank first. */
    public int[] getActiveRanks() {
        int[] result = new int[activeCards.size()];
        for(int i = 0; i < result.length; i++) { result[i] = activeCards.get(i).getRank(); }
        return result;
    }

    /**
     * Returns the numerical score of this hand, so that a better hand always has a higher score
     * and hands of equal value have equal scores.
     * @return The score of this hand.
     */
    public int score() { return score; }

    @Override public int compareTo(PLBadugiHand other) { return Integer.compare(this.score, other.score); }

    @Override public boolean equals(Object other) {
        return other instanceof PLBadugiHand h && h.allCards.equals(this.allCards);
    }

    @Override public int hashCode() { return allCards.hashCode(); }

    @Override public String toString() {
        StringBuilder ranks = new StringBuilder();
        for(Card c: activeCards) { ranks.append(Card.RANKS.charAt(c.getRank() - 1)); }
        return allCards + "(" + ranks + ")";
    }

    // --- Fast evaluation directly from card indices, for Monte Carlo simulations. ---

    /**
     * Computes the score of the hand made of the four cards with the given indices. The result is the same
     * as {@code score()} of the corresponding {@code PLBadugiHand}, but no objects are created.
     * @return The score of these four cards as a badugi hand.
     */
    public static int score(int c0, int c1, int c2, int c3) {
        return bestSubset(c0, c1, c2, c3) >>> 4;
    }

    /**
     * Computes the active cards of the hand made of the four cards with the given indices.
     * @return A bitmask whose bit i is on if and only if card ci is active.
     */
    public static int activeMask(int c0, int c1, int c2, int c3) {
        return bestSubset(c0, c1, c2, c3) & 15;
    }

    // Returns (score << 4) | mask for the best badugi subset of the four cards.
    private static int bestSubset(int c0, int c1, int c2, int c3) {
        int[] c = { c0, c1, c2, c3 };
        int best = -1;
        for(int mask = 1; mask < 16; mask++) {
            int suits = 0, ranks = 0, n = 0;
            boolean ok = true;
            for(int i = 0; i < 4 && ok; i++) {
                if((mask & (1 << i)) == 0) { continue; }
                int suitBit = 1 << (c[i] / 13), rankBit = 1 << (c[i] % 13);
                if((suits & suitBit) != 0 || (ranks & rankBit) != 0) { ok = false; }
                suits |= suitBit; ranks |= rankBit; n++;
            }
            if(!ok) { continue; }
            // Score: number of active cards, then the active ranks from highest to lowest, lower is better.
            int key = n, written = 0;
            for(int r = 12; r >= 0; r--) {
                if((ranks & (1 << r)) != 0) { key = (key << 4) | (12 - r); written++; }
            }
            key <<= 4 * (4 - written);
            int candidate = (key << 4) | mask;
            if(candidate > best) { best = candidate; }
        }
        return best;
    }
}
