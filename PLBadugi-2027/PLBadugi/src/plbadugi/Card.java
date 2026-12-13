package plbadugi;

/**
 * An immutable playing card of the ordinary 52-card deck. Each card exists exactly once,
 * so cards can be compared with {@code ==} as well as {@code equals}, and used as keys
 * in hash sets and hash maps.
 * @author Ilkka Kokkarinen
 */
public final class Card implements Comparable<Card> {

    /** The suit characters in the order of suit numbers 0 to 3. */
    public static final String SUITS = "cdhs";
    /** The rank characters in the order of ranks 1 (ace) to 13 (king). */
    public static final String RANKS = "a23456789tjqk";

    private static final Card[] ALL = new Card[52];
    static {
        for(int suit = 0; suit < 4; suit++) {
            for(int rank = 1; rank <= 13; rank++) {
                ALL[index(suit, rank)] = new Card(suit, rank);
            }
        }
    }

    private final int suit, rank;
    private final String repr;

    private Card(int suit, int rank) {
        this.suit = suit;
        this.rank = rank;
        this.repr = "" + RANKS.charAt(rank - 1) + SUITS.charAt(suit);
    }

    private static int index(int suit, int rank) { return 13 * suit + rank - 1; }

    /**
     * Returns the card with the given suit and rank.
     * @param suit The suit of the card, from 0 to 3.
     * @param rank The rank of the card, from 1 (ace) to 13 (king).
     * @return The unique card object with this suit and rank.
     */
    public static Card of(int suit, int rank) {
        if(suit < 0 || suit > 3 || rank < 1 || rank > 13) {
            throw new IllegalArgumentException("No card with suit " + suit + " and rank " + rank);
        }
        return ALL[index(suit, rank)];
    }

    /**
     * Returns the card with the given index.
     * @param index The index of the card, from 0 to 51, as given by {@link #index()}.
     * @return The unique card object with this index.
     */
    public static Card of(int index) { return ALL[index]; }

    /**
     * Returns the card from its two-character string representation, such as "as" or "Td".
     * @param s The string representation of the card, rank first, case insensitive.
     * @return The unique card object for this string.
     */
    public static Card from(String s) {
        if(s.length() != 2) {
            throw new IllegalArgumentException("String " + s + " is not a proper card");
        }
        s = s.toLowerCase();
        int rank = RANKS.indexOf(s.charAt(0)) + 1;
        int suit = SUITS.indexOf(s.charAt(1));
        if(rank < 1 || suit < 0) {
            throw new IllegalArgumentException("String " + s + " is not a proper card");
        }
        return of(suit, rank);
    }

    /** @return The suit of this card, from 0 to 3. */
    public int getSuit() { return suit; }

    /** @return The rank of this card, from 1 (ace) to 13 (king). */
    public int getRank() { return rank; }

    /** @return The index of this card, from 0 to 51, unique to each card. */
    public int index() { return index(suit, rank); }

    /**
     * Checks whether this card and the other card cannot both be part of the same badugi.
     * @param other The other card.
     * @return true if the two cards share a suit or a rank.
     */
    public boolean badugiConflict(Card other) {
        return this.suit == other.suit || this.rank == other.rank;
    }

    /** Cards are ordered by descending rank, then by descending suit. */
    @Override public int compareTo(Card other) {
        if(this.rank != other.rank) { return Integer.compare(other.rank, this.rank); }
        return Integer.compare(other.suit, this.suit);
    }

    @Override public boolean equals(Object other) { return this == other; }
    @Override public int hashCode() { return index(); }
    @Override public String toString() { return repr; }
}
