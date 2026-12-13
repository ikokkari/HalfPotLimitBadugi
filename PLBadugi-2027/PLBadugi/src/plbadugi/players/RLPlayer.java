package plbadugi.players;

import plbadugi.*;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * The reinforcement learning agent from earlier years of the course. Its betting lines were learned with
 * repeated self-play under the old full-pot limit rules, and are stored in the file tt.gz. In this version
 * the learned tables are frozen and shared read-only by all instances, so its play is repeatable.
 * The tables come from the old rules, so retraining them for half-pot limit is an open challenge.
 * @author Ilkka Kokkarinen
 */
public class RLPlayer implements PLBadugiPlayer {

    private static final double TEMPERATURE = 0.085;
    private static final double SOFT_EXP = Math.E;

    private static final int[][] choose = new int[14][14];
    static {
        for(int n = 0; n < 14; n++) {
            choose[n][1] = n;
            choose[n][n] = choose[n][0] = 1;
        }
        for(int n = 2; n < 14; n++) {
            for(int k = 2; k < n; k++) { choose[n][k] = choose[n - 1][k - 1] + choose[n - 1][k]; }
        }
    }

    private static final String[] dealerLines = { "CF", "CC", "CRF", "CRC", "CRRF", "CRRC", "RF", "RC", "RRF", "RRC", "RRR" };
    private static final String[] oppoLinesCheck = { "C", "RF", "RC", "RRF", "RRC" };
    private static final String[] oppoLinesBet = { "F", "C", "RF", "RC", "RR" };

    private static final int RANKS;
    private static final int BLUFFCATCHER, EIGHTHIGH, SIXHIGH;
    private static final List<Integer> rankThres = new ArrayList<>();
    static {
        int idx = 0, max = choose[13][4] + choose[13][3] + choose[13][2] + choose[13][1];
        int step = 1, count = 0;
        while(idx < max) {
            rankThres.add(idx);
            idx += step;
            if(++count == 4) { step++; count = 0; }
        }
        RANKS = rankThres.size() + 1;
        BLUFFCATCHER = approxRank(new int[] { 4, 3, 2 });
        EIGHTHIGH = approxRank(new int[] { 8, 7, 6, 5 });
        SIXHIGH = approxRank(new int[] { 6, 5, 4, 3 });
    }

    private static final int RAISES = PLBadugiRunner.MAX_RAISES + 2;

    private static final double[][] dealerLine3 = new double[RANKS][dealerLines.length];
    private static final double[][][][] dealerLine2 = new double[3][RANKS][RAISES][dealerLines.length];
    private static final double[][][][] dealerLine1 = new double[3][RANKS][RAISES * 2][dealerLines.length];
    private static final double[][][][] dealerLine0 = new double[3][RANKS][RAISES * 3][dealerLines.length];
    private static final double[][] oppoLineC3 = new double[RANKS][oppoLinesCheck.length];
    private static final double[][][][] oppoLineC2 = new double[3][RANKS][RAISES][oppoLinesCheck.length];
    private static final double[][][][] oppoLineC1 = new double[3][RANKS][RAISES * 2][oppoLinesCheck.length];
    private static final double[][][][] oppoLineC0 = new double[3][RANKS][RAISES * 3][oppoLinesCheck.length];
    private static final double[][] oppoLineB3 = new double[RANKS][oppoLinesBet.length];
    private static final double[][][][] oppoLineB2 = new double[3][RANKS][RAISES][oppoLinesBet.length];
    private static final double[][][][] oppoLineB1 = new double[3][RANKS][RAISES * 2][oppoLinesBet.length];
    private static final double[][][][] oppoLineB0 = new double[3][RANKS][RAISES * 3][oppoLinesBet.length];

    // Read the learned tables once, when the class is loaded. The file is looked up next to this class
    // first, and then in the current working directory.
    static {
        try(InputStream raw = openTables();
            Scanner s = new Scanner(new InputStreamReader(new GZIPInputStream(raw)))) {
            s.useLocale(Locale.ROOT);
            read(dealerLine3, s); read(dealerLine2, s); read(dealerLine1, s); read(dealerLine0, s);
            read(oppoLineC3, s); read(oppoLineC2, s); read(oppoLineC1, s); read(oppoLineC0, s);
            read(oppoLineB3, s); read(oppoLineB2, s); read(oppoLineB1, s); read(oppoLineB0, s);
        } catch(IOException e) {
            throw new UncheckedIOException("RLPlayer could not read its tables from tt.gz", e);
        }
    }

    private static InputStream openTables() throws IOException {
        InputStream in = RLPlayer.class.getResourceAsStream("tt.gz");
        return in != null ? in : new FileInputStream("tt.gz");
    }

    private static void read(double[] table, Scanner s) {
        for(int i = 0; i < table.length; i++) { table[i] = s.nextDouble(); }
    }
    private static void read(double[][] tables, Scanner s) { for(double[] t: tables) { read(t, s); } }
    private static void read(double[][][] tables, Scanner s) { for(double[][] t: tables) { read(t, s); } }
    private static void read(double[][][][] tables, Scanner s) { for(double[][][] t: tables) { read(t, s); } }

    private static int badugiRank(int[] ranks) {
        return switch(ranks.length) {
            case 4 -> choose[ranks[0] - 1][4] + choose[ranks[1] - 1][3] + choose[ranks[2] - 1][2] + choose[ranks[3] - 1][1];
            case 3 -> choose[13][4] + choose[ranks[0] - 1][3] + choose[ranks[1] - 1][2] + choose[ranks[2] - 1][1];
            case 2 -> choose[13][4] + choose[13][3] + choose[ranks[0] - 1][2] + choose[ranks[1] - 1][1];
            default -> choose[13][4] + choose[13][3] + choose[13][2] + choose[ranks[0] - 1][1];
        };
    }

    private static int approxRank(int[] ranks) {
        int trueRank = badugiRank(ranks);
        int idx = 0;
        while(idx < rankThres.size() && rankThres.get(idx) < trueRank) { idx++; }
        return idx;
    }

    private final Random rng;
    private String currentLine = "";
    private int position, totalRaises;
    private boolean lastSnow, nextSnow;

    public RLPlayer(Random rng) { this.rng = rng; }

    // Chooses a betting line with the softmax rule from the learned values of the lines.
    private int softMax(double[] a, int drawsRemaining) {
        double temp = TEMPERATURE * (1.0 + 0.02 * drawsRemaining);
        double sum = 0;
        for(double v: a) { sum += Math.pow(SOFT_EXP, v / temp); }
        double thres = rng.nextDouble() * sum;
        int idx = 0;
        while(idx < a.length - 1) {
            double w = Math.pow(SOFT_EXP, a[idx] / temp);
            if(thres < w) { break; }
            thres -= w;
            idx++;
        }
        return idx;
    }

    @Override public void startNewHand(int position, int handsToGo, long currentScore) {
        this.position = position;
        this.totalRaises = 0;
        this.lastSnow = this.nextSnow = false;
        this.currentLine = "";
    }

    @Override public int bettingAction(int drawsRemaining, PLBadugiHand hand, int pot, int raises, int toCall,
                                       int minRaise, int maxRaise, int opponentDrew) {
        int opD = Math.max(Math.min(opponentDrew, 2), 0);
        if(toCall / (double) pot > 0.1) { totalRaises++; }
        int tr = Math.min(totalRaises, RAISES - 1);
        int rank = approxRank(hand.getActiveRanks());
        if(position == 0 && raises == 0) { // choose our line as the dealer for this betting round
            double[] q = switch(drawsRemaining) {
                case 3 -> dealerLine3[rank];
                case 2 -> dealerLine2[opD][rank][tr];
                case 1 -> dealerLine1[opD][rank][tr];
                default -> dealerLine0[opD][rank][tr];
            };
            currentLine = dealerLines[softMax(q, drawsRemaining)];
        }
        else if(position == 1 && raises < 2) { // choose our line as the opponent for this betting round
            if(raises == 0) {
                double[] q = switch(drawsRemaining) {
                    case 3 -> oppoLineC3[rank];
                    case 2 -> oppoLineC2[opD][rank][tr];
                    case 1 -> oppoLineC1[opD][rank][tr];
                    default -> oppoLineC0[opD][rank][tr];
                };
                currentLine = oppoLinesCheck[softMax(q, drawsRemaining)];
            }
            else {
                double[] q = switch(drawsRemaining) {
                    case 3 -> oppoLineB3[rank];
                    case 2 -> oppoLineB2[opD][rank][tr];
                    case 1 -> oppoLineB1[opD][rank][tr];
                    default -> oppoLineB0[opD][rank][tr];
                };
                currentLine = oppoLinesBet[softMax(q, drawsRemaining)];
            }
        }

        char act = 'C';
        if(currentLine.length() > 0) {
            act = currentLine.charAt(0);
            currentLine = currentLine.substring(1);
        }
        if(act == 'F' && raises < 2 && drawsRemaining == 0 && rank <= EIGHTHIGH) { act = 'C'; }

        boolean weRaiseNow = act == 'R' || lastSnow;
        if(drawsRemaining == 0 && position == 1) {
            weRaiseNow |= toCall == 0 && opponentDrew > 0 && rank <= EIGHTHIGH;
        }
        weRaiseNow |= drawsRemaining == 0 && position == 0 && opponentDrew > 1 && rank <= EIGHTHIGH;
        weRaiseNow |= drawsRemaining == 0 && position == 0 && raises > 0 && rank <= SIXHIGH;
        weRaiseNow |= drawsRemaining == 0 && rank < 4;
        if(drawsRemaining == 0) {
            if(opponentDrew == 0 && raises > 1 && rank > SIXHIGH) { weRaiseNow = false; }
            if((totalRaises > 3 && raises > 0 || raises > 1) && opponentDrew < 2 && rank > BLUFFCATCHER) {
                weRaiseNow = false;
                act = 'F';
            }
        }
        if(drawsRemaining == 1 && raises > 0 && totalRaises > 3) {
            if(opponentDrew == 0 && rank > SIXHIGH) { weRaiseNow = false; }
            if(opponentDrew == 1 && !lastSnow && rank > BLUFFCATCHER) { weRaiseNow = false; }
        }

        lastSnow = false;
        if(weRaiseNow) {
            totalRaises++;
            if(maxRaise == minRaise) { return minRaise; }
            return maxRaise - rng.nextInt(maxRaise - minRaise) / 2;
        }
        if(act == 'F') {
            if(toCall < 0.05 * pot) { return toCall; }
            if(raises < 2 && drawsRemaining == 3 && rank > RANKS - 3) {
                nextSnow = true;
                totalRaises++;
                return maxRaise;
            }
            return -1;
        }
        return toCall;
    }

    @Override public List<Card> drawingAction(int drawsRemaining, PLBadugiHand hand, int pot, int dealerDrew) {
        List<Card> active = hand.getActiveCards();
        if(nextSnow) { lastSnow = true; return List.of(); }
        if(position == 0 && drawsRemaining > 1) {
            double bad = approxRank(hand.getActiveRanks()) / (double) RANKS;
            if(bad > 0.98 && rng.nextDouble() > 0.95) { lastSnow = true; return List.of(); }
        }
        else if(dealerDrew > 0 && active.size() == 4 && drawsRemaining < 2) {
            return List.of();
        }
        List<Card> pitch = new ArrayList<>();
        for(Card c: hand.getAllCards()) {
            if(c.getRank() > 12 - drawsRemaining || !active.contains(c)) { pitch.add(c); }
        }
        return pitch;
    }

    @Override public void handComplete(PLBadugiHand yourHand, PLBadugiHand opponentHand, int result) { }

    @Override public String getAgentName() { return "RLPlayer"; }
    @Override public String getAuthor() { return "Kokkarinen, Ilkka"; }
}
