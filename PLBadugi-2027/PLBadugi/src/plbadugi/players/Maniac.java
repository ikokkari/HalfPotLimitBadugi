package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Level 2, loose and aggressive. Bets and raises the maximum with almost anything, rarely folds before the
 * last round, and sometimes stands pat with nothing on the last draw to pretend it has a made hand.
 * Punishes timid agents, but gives away chips to anyone who calls it down with a decent hand.
 * @author Ilkka Kokkarinen
 */
public class Maniac implements PLBadugiPlayer {

    private final Random rng;
    private boolean snowing; // standing pat with a bad hand to represent a strong one

    public Maniac(Random rng) { this.rng = rng; }

    @Override public void startNewHand(int position, int handsToGo, long currentScore) { snowing = false; }

    // A rough strength between 0 and 1 from the number of active cards and the highest active card.
    private static double strength(PLBadugiHand hand) {
        int[] r = hand.getActiveRanks();
        return (r.length - 1) / 3.0 * (1.0 - 0.5 * (r[0] - 1) / 12.0);
    }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        double s = strength(hand);
        boolean made = hand.getActiveCards().size() == 4;
        if(drawsRemaining > 0) {
            if(rng.nextDouble() < 0.45 + 0.4 * s) { return maxRaise; }
            return toCall;
        }
        // Last betting round: keep pushing with a made hand or a snow, otherwise sometimes give up.
        if(made || snowing) {
            return rng.nextDouble() < (snowing ? 0.7 : 0.4 + 0.5 * s) ? maxRaise : toCall;
        }
        if(toCall == 0) { return rng.nextDouble() < 0.4 ? maxRaise : 0; }
        return rng.nextDouble() < 0.5 ? toCall : -1;
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        if(drawsRemaining == 1 && hand.getActiveCards().size() < 4 && rng.nextDouble() < 0.15) {
            snowing = true;
            return List.of();
        }
        return BadugiTools.standardDraw(hand, drawsRemaining);
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) { }

    @Override public String getAgentName() { return "Maniac"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
