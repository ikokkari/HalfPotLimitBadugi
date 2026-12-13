package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Tools shared by the example players: a standard drawing policy, and a Monte Carlo estimate of the
 * probability of winning at the showdown. DO NOT EDIT THIS CLASS, since the tournament always uses the
 * original version! Your agent may call these methods as they are, and to change any of them, copy
 * that code into your own agent class.
 * @author Ilkka Kokkarinen
 */
public final class BadugiTools {

    private BadugiTools() { }

    /**
     * The highest top card of a four-card badugi that the standard policy stands pat with.
     * @param drawsRemaining The draws remaining, including the current draw.
     */
    public static int patLimit(int drawsRemaining) {
        return switch(drawsRemaining) { case 3 -> 10; case 2 -> 11; default -> 13; };
    }

    /**
     * The highest active card that the standard policy keeps when it is not standing pat.
     * @param drawsRemaining The draws remaining, including the current draw.
     */
    public static int keepLimit(int drawsRemaining) {
        return switch(drawsRemaining) { case 3 -> 8; case 2 -> 9; default -> 11; };
    }

    /**
     * The standard drawing policy: stand pat with a good enough four-card badugi, otherwise replace the
     * inactive cards and the active cards that are too high to keep.
     * @param hand The current hand.
     * @param drawsRemaining The draws remaining, including this one.
     * @return The cards to replace.
     */
    public static List<Card> standardDraw(PLBadugiHand hand, int drawsRemaining) {
        List<Card> active = hand.getActiveCards();
        List<Card> pitch = new ArrayList<>(hand.getInactiveCards());
        if(active.size() == 4) {
            if(active.get(0).getRank() > patLimit(drawsRemaining)) { pitch.add(active.get(0)); }
            return pitch;
        }
        for(Card c: active) {
            if(c.getRank() > keepLimit(drawsRemaining)) { pitch.add(c); }
        }
        return pitch;
    }

    // The same policy on card indices: returns the bitmask of the cards to replace.
    private static int standardDrawMask(int[] c, int drawsRemaining) {
        int active = PLBadugiHand.activeMask(c[0], c[1], c[2], c[3]);
        int count = Integer.bitCount(active);
        int pitch = ~active & 15;
        int top = 0, topIdx = -1;
        for(int i = 0; i < 4; i++) {
            if((active & (1 << i)) == 0) { continue; }
            int rank = c[i] % 13 + 1;
            if(count == 4) {
                if(rank > top) { top = rank; topIdx = i; }
            }
            else if(rank > keepLimit(drawsRemaining)) { pitch |= 1 << i; }
        }
        if(count == 4 && top > patLimit(drawsRemaining)) { pitch |= 1 << topIdx; }
        return pitch;
    }

    /**
     * Estimates the probability that this hand wins at the showdown, if both players draw with the standard
     * policy from now on and the hand is not decided by a fold. Ties count as half a win. The opponent's hand
     * is guessed from how many cards the opponent drew: an opponent who drew k cards is assumed to have kept
     * 4 - k low cards of different suits and ranks.
     * @param hand The current hand of this agent.
     * @param drawsRemaining The draws remaining after the current betting round.
     * @param opponentDrew How many cards the opponent drew in the previous draw, or -1 if there was none.
     * @param samples The number of simulated deals. More samples give a more accurate estimate.
     * @param rng The random number generator of the agent.
     * @return The estimated probability of winning, between 0 and 1.
     */
    public static double equity(PLBadugiHand hand, int drawsRemaining, int opponentDrew, int samples, Random rng) {
        int[] mine0 = new int[4];
        for(int i = 0; i < 4; i++) { mine0[i] = hand.getAllCards().get(i).index(); }
        int[] mine = new int[4], opp = new int[4];
        boolean[] used = new boolean[52];
        double wins = 0;
        for(int s = 0; s < samples; s++) {
            Arrays.fill(used, false);
            for(int i = 0; i < 4; i++) { mine[i] = mine0[i]; used[mine[i]] = true; }
            guessOpponentHand(opp, opponentDrew, drawsRemaining + 1, used, rng);
            for(int d = drawsRemaining; d >= 1; d--) {
                replace(mine, standardDrawMask(mine, d), used, rng);
                replace(opp, standardDrawMask(opp, d), used, rng);
            }
            int a = PLBadugiHand.score(mine[0], mine[1], mine[2], mine[3]);
            int b = PLBadugiHand.score(opp[0], opp[1], opp[2], opp[3]);
            wins += a > b ? 1 : (a == b ? 0.5 : 0);
        }
        return wins / samples;
    }

    // Fills opp with a plausible hand for an opponent who drew the given number of cards.
    private static void guessOpponentHand(int[] opp, int drew, int drawWas, boolean[] used, Random rng) {
        if(drew < 0 || drew >= 4) { // no information: four random cards
            for(int i = 0; i < 4; i++) { opp[i] = drawCard(used, rng); }
            return;
        }
        int kept = 4 - drew;
        int limit = drew == 0 ? patLimit(drawWas) : keepLimit(drawWas);
        for(int attempt = 0; attempt < 20; attempt++) {
            int[] ranks = distinct(kept, limit, rng), suits = distinct(kept, 4, rng);
            boolean ok = true;
            for(int i = 0; i < kept && ok; i++) {
                opp[i] = 13 * (suits[i] - 1) + ranks[i] - 1;
                if(used[opp[i]]) { ok = false; }
            }
            if(ok) {
                for(int i = 0; i < kept; i++) { used[opp[i]] = true; }
                for(int i = kept; i < 4; i++) { opp[i] = drawCard(used, rng); }
                return;
            }
        }
        for(int i = 0; i < 4; i++) { opp[i] = drawCard(used, rng); }
    }

    // k distinct random integers from 1 to n.
    private static int[] distinct(int k, int n, Random rng) {
        int[] result = new int[k];
        for(int i = 0; i < k; i++) {
            boolean again;
            do {
                result[i] = rng.nextInt(n) + 1;
                again = false;
                for(int j = 0; j < i; j++) { if(result[j] == result[i]) { again = true; break; } }
            } while(again);
        }
        return result;
    }

    private static void replace(int[] cards, int mask, boolean[] used, Random rng) {
        for(int i = 0; i < 4; i++) {
            if((mask & (1 << i)) != 0) { cards[i] = drawCard(used, rng); }
        }
    }

    private static int drawCard(boolean[] used, Random rng) {
        int c;
        do { c = rng.nextInt(52); } while(used[c]);
        used[c] = true;
        return c;
    }
}
