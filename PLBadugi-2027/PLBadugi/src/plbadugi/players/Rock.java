package plbadugi.players;

import plbadugi.*;
import java.util.*;

/**
 * Level 2, tight and passive. Plays only good hands by a few fixed rules, bets them modestly, and folds
 * everything else as soon as the opponent bets. Easy to read, easy to bluff, but rarely loses a big pot.
 * @author Ilkka Kokkarinen
 */
public class Rock implements PLBadugiPlayer {

    public Rock(Random rng) { } // this agent makes no random choices

    @Override public void startNewHand(int position, int handsToGo, long currentScore) { }

    // A strong hand is worth betting and raising.
    private static boolean strong(PLBadugiHand hand, int drawsRemaining) {
        int[] r = hand.getActiveRanks();
        return r.length == 4 && r[0] <= (drawsRemaining == 0 ? 8 : 9);
    }

    // A playable hand is worth calling with, unless the price is too high.
    private static boolean playable(PLBadugiHand hand, int drawsRemaining) {
        int[] r = hand.getActiveRanks();
        return switch(drawsRemaining) {
            case 3, 2 -> r.length == 4 || (r.length == 3 && r[0] <= 7);
            case 1 -> r.length == 4 || (r.length == 3 && r[0] <= 5);
            default -> r.length == 4 && r[0] <= 11;
        };
    }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        if(strong(hand, drawsRemaining)) {
            return raises < 2 ? minRaise : toCall;
        }
        if(playable(hand, drawsRemaining) && toCall <= pot / 2) {
            return toCall;
        }
        return toCall == 0 ? 0 : -1; // check if free, otherwise fold
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        return BadugiTools.standardDraw(hand, drawsRemaining);
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) { }

    @Override public String getAgentName() { return "Rock"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
