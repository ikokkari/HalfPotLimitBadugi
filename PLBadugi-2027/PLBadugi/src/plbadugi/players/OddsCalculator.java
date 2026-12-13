package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Level 3, decision theory without psychology. Estimates its probability of winning with a Monte Carlo
 * simulation, calls when that probability beats the pot odds, and bets or raises when it is clearly ahead.
 * It never bluffs and never learns anything about its opponent, which a smarter agent can exploit.
 * @author Ilkka Kokkarinen
 */
public class OddsCalculator implements PLBadugiPlayer {

    private static final int SAMPLES = 200;
    private final Random rng;

    public OddsCalculator(Random rng) { this.rng = rng; }

    @Override public void startNewHand(int position, int handsToGo, long currentScore) { }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        double p = BadugiTools.equity(hand, drawsRemaining, opponentDrew, SAMPLES, rng);
        if(toCall == 0) {
            if(p > 0.75) { return maxRaise; }
            if(p > 0.6) { return minRaise; }
            return 0;
        }
        double potOdds = toCall / (double) (pot + toCall);
        if(p < potOdds) { return -1; }
        if(p > 0.7 + 0.05 * raises) { return p > 0.85 ? maxRaise : minRaise; }
        return toCall;
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        return BadugiTools.standardDraw(hand, drawsRemaining);
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) { }

    @Override public String getAgentName() { return "Odds Calculator"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
