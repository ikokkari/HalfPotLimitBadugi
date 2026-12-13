package plbadugi;

import java.io.*;
import java.lang.reflect.Constructor;
import java.util.*;
import java.util.concurrent.*;

/**
 * Plays heads-up half-pot limit badugi: single hands, heads-up matches of duplicate deals, and round-robin
 * tournaments between any number of agents. All randomness comes from seeded generators, so the same seed
 * always reproduces the same tournament exactly.
 *
 * <pre>
 * java -cp out plbadugi.PLBadugiRunner [--seed N] [--hands N] [--threads N] [--warn SECONDS] Agent1 Agent2 ...
 * java -cp out plbadugi.PLBadugiRunner --watch N Agent1 Agent2
 * </pre>
 * Agent names without a package are looked up in the package {@code plbadugi.players}.
 * @author Ilkka Kokkarinen
 */
public final class PLBadugiRunner {

    /** The ante that both players post before each hand. */
    public static final int ANTE = 1;
    /** The maximum number of bets and raises in one betting round. */
    public static final int MAX_RAISES = 4;
    /** The number of hands in one heads-up match. Must be even, since deals are played in pairs. */
    public static final int HANDS_PER_MATCH = 10_000;
    /** The minimum bet or raise in each betting round, indexed by the number of draws remaining. */
    private static final int[] MIN_BET = {4, 2, 2, 1};
    /** How many seconds a match may run before the tournament prints a warning about it. */
    private static long warnSeconds = 600;

    private PLBadugiRunner() { }

    /** Per-agent bookkeeping of one match: decisions made, time used and exceptions thrown. */
    public static final class AgentStats {
        long decisions, nanos, errors;
        String firstError;
        /** @return The number of decisions the agent made. */
        public long decisions() { return decisions; }
        /** @return The total time the agent used for its decisions, in nanoseconds. */
        public long nanos() { return nanos; }
        /** @return The number of exceptions the agent threw. */
        public long errors() { return errors; }
        /** @return The first exception the agent threw, or null if none. */
        public String firstError() { return firstError; }
        void error(Exception e) {
            errors++;
            if(firstError == null) { firstError = e.toString(); }
        }
    }

    // A utility method to output a message, if there is somewhere to output it.
    private static void message(PrintWriter out, String msg) {
        if(out != null) { out.println(msg); out.flush(); }
    }

    /**
     * Plays one hand of badugi between two players.
     * @param deck The deck to deal from, already shuffled for this hand.
     * @param players The two players, dealer first.
     * @param stats The bookkeeping objects of the two players, in the same order.
     * @param out Where to print the events of this hand, or null for silence.
     * @param handsToGo The number of hands left in the match, including this one.
     * @param score0 The match score of the dealer before this hand.
     * @return The number of chips won by the dealer, negative if the dealer lost.
     */
    public static int playOneHand(Deck deck, PLBadugiPlayer[] players, AgentStats[] stats,
                                  PrintWriter out, int handsToGo, long score0) {
        String[] names = { players[0].getAgentName(), players[1].getAgentName() };
        message(out, "\n----\n" + names[0] + " (dealer) vs. " + names[1] + ". Both players ante " + ANTE + ".");
        int pot = 2 * ANTE;
        int[] totalBets = { ANTE, ANTE };
        int[] drawCounts = { -1, -1 };
        PLBadugiHand[] hands = { deck.drawHand(), deck.drawHand() };

        for(int p = 0; p < 2; p++) {
            try { players[p].startNewHand(p, handsToGo, p == 0 ? score0 : -score0); }
            catch(Exception e) { stats[p].error(e); }
        }

        for(int drawsRemaining = 3; drawsRemaining >= 0; drawsRemaining--) {
            message(out, "Pot is " + pot + " chips, " + drawsRemaining + " draws remain. "
                    + names[0] + " has " + hands[0] + ", " + names[1] + " has " + hands[1] + ".");
            int curr = 0;      // The dealer acts first in every betting round.
            int calls = -1;    // The round ends when a check or call follows a bet, or both players check.
            int raises = 0;    // Bets and raises made in this round.
            int lastIncrement = MIN_BET[drawsRemaining];
            while(calls < 1) {
                int other = 1 - curr;
                int toCall = totalBets[other] - totalBets[curr];
                int minRaise, maxRaise;
                if(raises < MAX_RAISES) {
                    int minIncrement = Math.max(MIN_BET[drawsRemaining], lastIncrement);
                    minRaise = toCall + minIncrement;
                    maxRaise = toCall + Math.max(minIncrement, (pot + toCall) / 2); // half-pot limit
                }
                else { minRaise = maxRaise = toCall; }
                int action;
                long start = System.nanoTime();
                try {
                    action = players[curr].bettingAction(drawsRemaining, hands[curr], pot, raises, toCall,
                            minRaise, maxRaise, drawCounts[other]);
                } catch(Exception e) {
                    stats[curr].error(e);
                    message(out, names[curr] + ": bettingAction failed with " + e);
                    action = 0; // any failure is a check or a fold
                }
                stats[curr].nanos += System.nanoTime() - start;
                stats[curr].decisions++;
                if(toCall == 0 && action < 0) { action = 0; }
                if(action > maxRaise) { action = maxRaise; }
                if(action > toCall && action < minRaise) { action = toCall; }

                if(action < toCall) {
                    message(out, names[curr] + " FOLDS. " + names[other] + " wins " + totalBets[curr] + " chips.");
                    return finish(players, stats, hands, false, curr == 0 ? -totalBets[0] : totalBets[1]);
                }
                if(action == toCall) {
                    message(out, names[curr] + (toCall == 0 ? " CHECKS." : " CALLS " + toCall + "."));
                    calls++;
                }
                else {
                    message(out, names[curr] + (toCall == 0 ? " BETS " : " RAISES ") + (action - toCall) + ".");
                    raises++;
                    calls = 0;
                    lastIncrement = action - toCall;
                }
                pot += action;
                totalBets[curr] += action;
                curr = other;
            }

            if(drawsRemaining > 0) {
                for(int p = 0; p < 2; p++) {
                    long start = System.nanoTime();
                    try {
                        List<Card> pitch = players[p].drawingAction(drawsRemaining, hands[p], pot,
                                p == 0 ? -1 : drawCounts[0]);
                        List<Card> toReplace = new ArrayList<>(pitch); // copy, so the agent's list cannot change
                        if(toReplace.size() > 4 || new HashSet<>(toReplace).size() != toReplace.size()
                                || !hands[p].getAllCards().containsAll(toReplace)) {
                            throw new IllegalArgumentException("Illegal cards to replace: " + toReplace);
                        }
                        hands[p] = hands[p].withReplaced(toReplace, deck);
                        drawCounts[p] = toReplace.size();
                        message(out, names[p] + " draws " + toReplace.size() + ": " + toReplace + ".");
                    } catch(Exception e) {
                        stats[p].error(e);
                        stats[p].nanos += System.nanoTime() - start;
                        message(out, names[p] + ": drawingAction failed with " + e + ". The hand is forfeited.");
                        return finish(players, stats, hands, false, p == 0 ? -totalBets[0] : totalBets[1]);
                    }
                    stats[p].nanos += System.nanoTime() - start;
                    stats[p].decisions++;
                }
            }
        }

        int showdown = hands[0].compareTo(hands[1]);
        int result = showdown < 0 ? -totalBets[0] : (showdown > 0 ? totalBets[1] : 0);
        message(out, "Showdown: " + names[0] + " has " + hands[0] + ", " + names[1] + " has " + hands[1] + ". "
                + (showdown == 0 ? "The pot is split." : names[showdown > 0 ? 0 : 1] + " wins " + Math.abs(result) + " chips."));
        return finish(players, stats, hands, true, result);
    }

    // Informs both players of the result of the hand, and returns that result for the dealer.
    private static int finish(PLBadugiPlayer[] players, AgentStats[] stats, PLBadugiHand[] hands,
                              boolean showdown, int result) {
        for(int p = 0; p < 2; p++) {
            try { players[p].handComplete(hands[p], showdown ? hands[1 - p] : null, p == 0 ? result : -result); }
            catch(Exception e) { stats[p].error(e); }
        }
        return result;
    }

    /** The outcome of one heads-up match. */
    public record MatchResult(String classA, String classB, String nameA, String nameB, String authorA,
                              String authorB, long scoreA, AgentStats statsA, AgentStats statsB) { }

    /**
     * Plays one heads-up match between two agent classes. Both agents are created fresh for this match,
     * each with its own generator seeded from the match seed. The hands come in pairs that use the same
     * deal with the seats swapped.
     * @param classA The first agent class.
     * @param classB The second agent class.
     * @param matchSeed The seed that determines everything random in this match.
     * @param hands The number of hands to play, rounded up to an even number.
     * @param out Where to print the events of every hand, or null for silence.
     * @return The result of the match.
     */
    public static MatchResult playMatch(Class<?> classA, Class<?> classB, long matchSeed, int hands, PrintWriter out) {
        hands += hands % 2;
        AgentStats statsA = new AgentStats(), statsB = new AgentStats();
        PLBadugiPlayer a = create(classA, new Random(mix(matchSeed, 1)), statsA);
        PLBadugiPlayer b = create(classB, new Random(mix(matchSeed, 2)), statsB);
        if(a == null || b == null) { // an agent that cannot be created forfeits the match
            long score = (a == null ? -1 : 0) + (b == null ? 1 : 0);
            return new MatchResult(classA.getName(), classB.getName(), classA.getSimpleName(), classB.getSimpleName(),
                    "?", "?", score, statsA, statsB);
        }
        long score = 0;
        try { a.startNewMatch(hands); } catch(Exception e) { statsA.error(e); }
        try { b.startNewMatch(hands); } catch(Exception e) { statsB.error(e); }
        for(int h = 0; h < hands; h++) {
            Deck deck = new Deck(new Random(mix(matchSeed, 1000 + h / 2))); // same deal for both hands of a pair
            boolean aDeals = h % 2 == 0;
            PLBadugiPlayer[] seats = aDeals ? new PLBadugiPlayer[] { a, b } : new PLBadugiPlayer[] { b, a };
            AgentStats[] seatStats = aDeals ? new AgentStats[] { statsA, statsB } : new AgentStats[] { statsB, statsA };
            int result = playOneHand(deck, seats, seatStats, out, hands - h, aDeals ? score : -score);
            score += aDeals ? result : -result;
        }
        try { a.finishedMatch(score); } catch(Exception e) { statsA.error(e); }
        try { b.finishedMatch(-score); } catch(Exception e) { statsB.error(e); }
        return new MatchResult(classA.getName(), classB.getName(), a.getAgentName(), b.getAgentName(),
                a.getAuthor(), b.getAuthor(), score, statsA, statsB);
    }

    // Creates an agent object with its public constructor that takes a Random argument.
    private static PLBadugiPlayer create(Class<?> cls, Random rng, AgentStats stats) {
        try {
            Constructor<?> cons = cls.getConstructor(Random.class);
            return (PLBadugiPlayer) cons.newInstance(rng);
        } catch(Exception e) {
            stats.error(e);
            return null;
        }
    }

    /**
     * Mixes two numbers into a well-scrambled seed (the SplitMix64 finalizer).
     * @return The mixed seed.
     */
    public static long mix(long a, long b) {
        long z = a * 0x9E3779B97F4A7C15L + b + 0x632BE59BD9B4E019L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * Plays the round-robin tournament between the given agent classes, one match for every pair, in parallel.
     * Everything that agents print to the console during the matches is discarded.
     * @param classes The agent classes. The same class may appear several times.
     * @param seed The tournament seed.
     * @param hands The number of hands in each match.
     * @param threads The number of matches to play at the same time.
     * @param out Where to print the results.
     */
    public static void tournament(List<Class<?>> classes, long seed, int hands, int threads, PrintStream out)
            throws InterruptedException, ExecutionException {
        int n = classes.size();
        List<int[]> pairs = new ArrayList<>();
        for(int i = 0; i < n; i++) { for(int j = i + 1; j < n; j++) { pairs.add(new int[] { i, j }); } }
        out.printf("Tournament seed %d, %d hands per match, %d matches.%n%n", seed, hands, pairs.size());
        out.flush();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CompletionService<Integer> done = new ExecutorCompletionService<>(pool);
        MatchResult[] results = new MatchResult[pairs.size()];
        Map<Integer, Long> running = new ConcurrentHashMap<>(); // match index -> start time in nanoseconds
        for(int k = 0; k < pairs.size(); k++) {
            int[] pr = pairs.get(k);
            long matchSeed = mix(seed, k);
            int index = k;
            done.submit(() -> {
                running.put(index, System.nanoTime());
                try { results[index] = playMatch(classes.get(pr[0]), classes.get(pr[1]), matchSeed, hands, null); }
                finally { running.remove(index); }
                return index;
            });
        }
        // A watchdog that names every match still running after the warning time, once per match,
        // so that an agent stuck in an infinite loop can be found from the output.
        Set<Integer> warned = ConcurrentHashMap.newKeySet();
        ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "watchdog"); t.setDaemon(true); return t;
        });
        watchdog.scheduleAtFixedRate(() -> {
            long now = System.nanoTime();
            for(Map.Entry<Integer, Long> e: running.entrySet()) {
                if(now - e.getValue() > warnSeconds * 1_000_000_000L && warned.add(e.getKey())) {
                    int[] pr = pairs.get(e.getKey());
                    out.printf("WARNING: %s vs. %s still running after %d seconds.%n",
                            classes.get(pr[0]).getSimpleName(), classes.get(pr[1]).getSimpleName(),
                            (now - e.getValue()) / 1_000_000_000L);
                    out.flush();
                }
            }
        }, 1, 1, TimeUnit.SECONDS);
        // Agents are silenced while the matches are played, but each match result is printed and
        // flushed as soon as that match finishes, so a stuck match is easy to identify.
        PrintStream silent = new PrintStream(OutputStream.nullOutputStream());
        PrintStream realOut = System.out, realErr = System.err;
        System.setOut(silent); System.setErr(silent);
        try {
            for(int count = 1; count <= pairs.size(); count++) {
                MatchResult r = results[done.take().get()];
                out.printf("[%d/%d] %-20s vs. %-20s %+12d%n", count, pairs.size(), r.nameA(), r.nameB(), r.scoreA());
                out.flush();
            }
        }
        finally { System.setOut(realOut); System.setErr(realErr); pool.shutdown(); watchdog.shutdownNow(); }

        int[] matchpoints = new int[n];
        long[] chips = new long[n], decisions = new long[n], nanos = new long[n], errors = new long[n];
        String[] names = new String[n], authors = new String[n], firstErrors = new String[n];
        for(int k = 0; k < results.length; k++) {
            MatchResult r = results[k];
            int i = pairs.get(k)[0], j = pairs.get(k)[1];
            names[i] = classes.get(i).getSimpleName(); names[j] = classes.get(j).getSimpleName();
            authors[i] = r.authorA(); authors[j] = r.authorB();
            if(r.scoreA() > 0) { matchpoints[i] += 2; } else if(r.scoreA() < 0) { matchpoints[j] += 2; }
            else { matchpoints[i]++; matchpoints[j]++; }
            chips[i] += r.scoreA(); chips[j] -= r.scoreA();
            decisions[i] += r.statsA().decisions; decisions[j] += r.statsB().decisions;
            nanos[i] += r.statsA().nanos; nanos[j] += r.statsB().nanos;
            errors[i] += r.statsA().errors; errors[j] += r.statsB().errors;
            if(firstErrors[i] == null) { firstErrors[i] = r.statsA().firstError; }
            if(firstErrors[j] == null) { firstErrors[j] = r.statsB().firstError; }
        }
        Integer[] order = new Integer[n];
        for(int i = 0; i < n; i++) { order[i] = i; }
        Arrays.sort(order, (x, y) -> matchpoints[x] != matchpoints[y] ? matchpoints[y] - matchpoints[x]
                : Long.compare(chips[y], chips[x]));
        out.printf("%n%4s  %-20s %-24s %4s %14s %10s %7s%n", "Rank", "Agent", "Author", "MP", "Chips", "us/dec", "Errors");
        for(int r = 0; r < n; r++) {
            int i = order[r];
            out.printf("%4d  %-20s %-24s %4d %+14d %10.1f %7d%n", r + 1, names[i], authors[i], matchpoints[i], chips[i],
                    decisions[i] == 0 ? 0.0 : nanos[i] / 1000.0 / decisions[i], errors[i]);
        }
        for(int i = 0; i < n; i++) {
            if(firstErrors[i] != null) { out.println("First error of " + names[i] + ": " + firstErrors[i]); }
        }
    }

    /** The example players, used when no agents are given on the command line. */
    private static final String[] EXAMPLES = {
            "CallingStation", "Rock", "Maniac", "OddsCalculator", "Shark", "RLPlayer"
    };

    private static Class<?> findClass(String name) throws ClassNotFoundException {
        try { return Class.forName(name); }
        catch(ClassNotFoundException e) { return Class.forName("plbadugi.players." + name); }
    }

    /**
     * Runs a tournament, or with --watch, plays a few hands between two agents and prints every event.
     */
    public static void main(String[] args) throws Exception {
        long seed = 12345;
        int hands = HANDS_PER_MATCH, watch = 0, threads = Runtime.getRuntime().availableProcessors();
        List<String> agents = new ArrayList<>();
        for(int i = 0; i < args.length; i++) {
            switch(args[i]) {
                case "--seed" -> seed = Long.parseLong(args[++i]);
                case "--hands" -> hands = Integer.parseInt(args[++i]);
                case "--threads" -> threads = Integer.parseInt(args[++i]);
                case "--watch" -> watch = Integer.parseInt(args[++i]);
                case "--warn" -> warnSeconds = Long.parseLong(args[++i]);
                default -> agents.add(args[i]);
            }
        }
        if(agents.isEmpty()) { agents.addAll(List.of(EXAMPLES)); }
        List<Class<?>> classes = new ArrayList<>();
        for(String name: agents) { classes.add(findClass(name)); }
        if(watch > 0) {
            if(classes.size() < 2) { classes.add(classes.get(0)); }
            MatchResult r = playMatch(classes.get(0), classes.get(1), seed, watch, new PrintWriter(System.out));
            System.out.printf("%nMatch result for %s: %+d%n", r.nameA(), r.scoreA());
        }
        else {
            tournament(classes, seed, hands, threads, System.out);
        }
    }
}