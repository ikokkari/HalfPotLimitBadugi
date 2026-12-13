package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Level 1, passive and loose. Never bets, never raises, never folds: it checks or calls everything
 * and draws with the standard policy. Any agent that thinks about money at all should beat it.
 * @author Ilkka Kokkarinen
 */
public class CallingStation implements PLBadugiPlayer {

    public CallingStation(Random rng) { } // this agent makes no random choices

    @Override public void startNewHand(int position, int handsToGo, long currentScore) { }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        return toCall;
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        return BadugiTools.standardDraw(hand, drawsRemaining);
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) { }

    @Override public String getAgentName() { return "Calling Station"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
