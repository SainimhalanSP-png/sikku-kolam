package sikku.kolam;

import java.util.BitSet;

/**
 * Counts the lines of a kolam without following any of them.
 *
 * Silver and Williams (2015) proved that the number of closed curves in a drawing like this equals the
 * nullity, modulo 2, of the Laplacian matrix of its graph. Here the graph has a vertex for each dot and an
 * edge for each crossing. The matrix has a row and a column per dot: 1 where two dots share a crossing, and
 * on the diagonal 1 if the dot has an odd number of crossings.
 *
 * The site follows the lines to count them, because it needs their order anyway. This gives the same number
 * by a completely different route, so if the two ever disagree there is a mistake in one of them.
 */
public final class LineCount {

    private LineCount() {}

    public static int byMatrix(Kolam kolam) {
        Layout layout = kolam.layout();
        int dots = layout.dots().size();
        BitSet[] rows = new BitSet[dots];
        for (int i = 0; i < dots; i++) rows[i] = new BitSet(dots);
        for (Layout.Gap gap : layout.gaps()) {
            if (!kolam.crossed(gap.index())) continue;
            rows[gap.a()].flip(gap.b());
            rows[gap.b()].flip(gap.a());
            rows[gap.a()].flip(gap.a());
            rows[gap.b()].flip(gap.b());
        }
        return dots - rank(rows, dots);
    }

    /** Gaussian elimination where the only numbers are 0 and 1, so subtracting a row is just XOR. */
    private static int rank(BitSet[] rows, int columns) {
        int rank = 0;
        for (int column = 0; column < columns && rank < rows.length; column++) {
            int pivot = rank;
            while (pivot < rows.length && !rows[pivot].get(column)) pivot++;
            if (pivot == rows.length) continue;
            BitSet swap = rows[pivot];
            rows[pivot] = rows[rank];
            rows[rank] = swap;
            for (int r = rank + 1; r < rows.length; r++) {
                if (rows[r].get(column)) rows[r].xor(rows[rank]);
            }
            rank++;
        }
        return rank;
    }
}
