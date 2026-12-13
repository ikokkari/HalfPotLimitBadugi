package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Level 4, decision theory with opponent modelling. Starts from the same Monte Carlo estimate as the
 * Odds Calculator, and then learns two things about its opponent during the match:
 * <ul>
 * <li>Calibration: when the opponent bets and Shark calls down to the showdown, does Shark win as often
 * as its estimate predicted? Against a tight opponent it wins less often, so it folds more. Against
 * a bluffer it wins more often, so it calls more.</li>
 * <li>Fold rate: how often the opponent folds when Shark bets. Against an opponent who folds too much,
 * Shark starts bluffing.</li>
 * </ul>
 * Still far from perfect, so there is room for students to beat it.
 * @author Ilkka Kokkarinen
 */
public class Shark implements PLBadugiPlayer {

    private static final int SAMPLES = 300;
    private final Random rng;

    // Opponent statistics over the whole match.
    private double predictedWins, actualWins;       // after calling the opponent's bets down to the showdown
    private int ourBettingHands, oppFoldsToOurBets; // hands where we bet, and how many the opponent folded

    // State of the current hand.
    private boolean weBet, facedBet;
    private double facedBetEquity;

    public Shark(Random rng) { this.rng = rng; }

    @Override public void startNewHand(int position, int handsToGo, long currentScore) {
        weBet = facedBet = false;
    }

    // Statistics with prior pseudo-counts, so that the estimates are sensible from the first hand on.
    private double calibration() {
        return Math.max(0.5, Math.min(1.5, (actualWins + 5.0) / (predictedWins + 5.0)));
    }
    private double oppFoldRate() { return (oppFoldsToOurBets + 1.0) / (ourBettingHands + 3.0); }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        double p = BadugiTools.equity(hand, drawsRemaining, opponentDrew, SAMPLES, rng);
        double foldRate = oppFoldRate();
        int action;
        if(toCall == 0) {
            if(p > 0.6) {
                action = p > 0.8 ? maxRaise : minRaise + (maxRaise - minRaise) / 2;
            }
            else if(p < 0.3 && rng.nextDouble() < Math.max(0, foldRate - 0.35) * (drawsRemaining == 0 ? 1.0 : 0.5)) {
                action = maxRaise; // bluff, but only against opponents who fold more than they should
            }
            else { action = 0; }
        }
        else {
            facedBet = true;
            facedBetEquity = p;
            double q = Math.min(1.0, p * calibration());
            double potOdds = toCall / (double) (pot + toCall);
            if(q < potOdds) { action = -1; }
            else if(q > 0.7 + 0.05 * raises) { action = q > 0.85 ? maxRaise : minRaise; }
            else { action = toCall; }
        }
        if(action > toCall) { weBet = true; }
        return action;
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        return BadugiTools.standardDraw(hand, drawsRemaining);
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) {
        if(weBet) {
            ourBettingHands++;
            if(opponentHand == null && result > 0) { oppFoldsToOurBets++; }
        }
        if(facedBet && opponentHand != null) {
            predictedWins += facedBetEquity;
            actualWins += result > 0 ? 1 : (result == 0 ? 0.5 : 0);
        }
    }

    @Override public String getAgentName() { return "Shark"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
