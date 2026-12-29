package sikku.kolam;

import java.util.ArrayList;
import java.util.List;

/**
 * How two kolams differ. If they use the same dots, one is turned and flipped every possible way until it
 * matches the other as closely as it can, so the same kolam drawn from another side of the doorstep
 * is not mistaken for a different one.
 */
public record Comparison(boolean sameDots, Move move, List<Integer> differentGaps, int gaps) {

    public static Comparison of(Kolam first, Kolam second) {
        List<Move> moves = second.layout().movesTo(first.layout());
        if (moves.isEmpty()) return new Comparison(false, null, List.of(), 0);
        Move best = null;
        List<Integer> fewest = null;
        for (Move move : moves) {
            List<Integer> different = differences(first, second.moved(move));
            if (fewest == null || different.size() < fewest.size()) {
                best = move;
                fewest = different;
            }
        }
        return new Comparison(true, best, fewest, first.layout().gaps().size());
    }

    private static List<Integer> differences(Kolam a, Kolam b) {
        List<Integer> different = new ArrayList<>();
        for (int g = 0; g < a.layout().gaps().size(); g++) if (a.crossed(g) != b.crossed(g)) different.add(g);
        return different;
    }

    public boolean same() {
        return sameDots && differentGaps.isEmpty();
    }

    /** Share of gaps that match, from 0 to 1. */
    public double match() {
        return !sameDots ? 0 : gaps == 0 ? 1 : 1 - (double) differentGaps.size() / gaps;
    }
}
