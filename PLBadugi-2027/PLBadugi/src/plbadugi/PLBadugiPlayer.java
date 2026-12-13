package plbadugi;

import java.util.*;

/**
 * The interface that every badugi agent implements. In addition to these methods, every agent class must
 * have a public constructor that takes one {@code java.util.Random} argument, and the agent must make all
 * of its random choices with that generator so that every match can be repeated exactly.
 * @author Ilkka Kokkarinen
 */
public interface PLBadugiPlayer {

    /**
     * Informs the agent that a new heads-up match is starting.
     * @param handsToGo How many hands this match consists of.
     */
    default void startNewMatch(int handsToGo) { }

    /**
     * Informs the agent that the current heads-up match has ended.
     * @param finalScore The total number of chips won by this agent during the match.
     */
    default void finishedMatch(long finalScore) { }

    /**
     * Informs the agent that a new hand is starting.
     * @param position 0 if this agent is the dealer in this hand, 1 if the opponent is.
     * @param handsToGo The number of hands left to play in this match, including this one.
     * @param currentScore The chips won by this agent so far in this match.
     */
    void startNewHand(int position, int handsToGo, long currentScore);

    /**
     * Asks the agent what betting action it wants to perform.
     * @param drawsRemaining How many draws are remaining after this betting round, from 3 down to 0.
     * @param hand The current hand held by this agent.
     * @param pot The current size of the pot.
     * @param raises The number of bets and raises made so far in this betting round.
     * @param toCall The number of chips needed to call. Zero means the agent may check.
     * @param minRaise The smallest number of chips the agent may push in to bet or raise.
     * @param maxRaise The largest number of chips the agent may push in to bet or raise. If no more raises
     * are allowed in this round, both minRaise and maxRaise equal toCall.
     * @param opponentDrew How many cards the opponent drew in the previous draw, or -1 in the first round.
     * @return The number of chips that the agent pushes into the pot. Less than toCall folds, toCall checks
     * or calls, any amount from minRaise up bets or raises, and anything above maxRaise is reduced to
     * maxRaise. An amount between toCall and minRaise counts as a call.
     */
    int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                      int minRaise, int maxRaise, int opponentDrew);

    /**
     * Asks the agent which cards it wants to replace in this draw.
     * @param drawsRemaining How many draws are remaining, including this one, from 3 down to 1.
     * @param hand The current hand held by this agent.
     * @param pot The current size of the pot.
     * @param dealerDrew How many cards the dealer drew in this draw, or -1 if this agent is the dealer.
     * @return The cards of the hand to replace, without duplicates. An empty list stands pat.
     */
    List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew);

    /**
     * Reports the result of the hand that just ended, whether by fold or by showdown.
     * @param yourHand The hand held by this agent at the end.
     * @param opponentHand The hand held by the opponent at the showdown, or null if either player folded.
     * @param result The chips won (positive) or lost (negative) by this agent in this hand.
     */
    void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result);

    /** @return The nickname of this agent. */
    String getAgentName();

    /** @return The author of this agent, in the format "Last, First". */
    String getAuthor();
}
