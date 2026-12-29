package sikku.kolam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Where the dots (pulli) go.
 *
 * A layout is written the way people count dots aloud, one number per row: 1-3-5-3-1 or 5-5-5-5-5.
 * That is enough to tell the two traditional arrangements apart. If all rows are odd (or all even)
 * the dots line up in columns, which is ner pulli. If the count switches between odd and even on
 * every row, each row sits in the gaps of the row above, which is idukku pulli.
 *
 * Lines can cross halfway between two dots that are next to each other. On straight rows they can also
 * cross in the middle of four dots, joining two of them corner to corner.
 */
public final class Layout {

    public enum Style { NER, IDUKKU }

    public record Dot(int index, int row, int place, double x, double y) {}

    /**
     * A place where lines can cross, between dots a and b. sideA is the side of dot a that faces b.
     * If the place is the middle of four dots, rival is the gap that joins the other two corners there,
     * because lines can only cross one way at one spot. Otherwise rival is -1.
     */
    public record Gap(int index, int a, int sideA, int b, int sideB, boolean slanted, int rival) {}

    private static final int MAX_ACROSS = 25;
    private static final int MAX_DOTS = 400;

    // Sides are numbered clockwise. Each entry is {step in x, step in rows}.
    private static final int[][] NER_SIDES = {{0, -1}, {2, -1}, {2, 0}, {2, 1}, {0, 1}, {-2, 1}, {-2, 0}, {-2, -1}};
    private static final int[][] IDUKKU_SIDES = {{1, -1}, {2, 0}, {1, 1}, {-1, 1}, {-2, 0}, {-1, -1}};

    private final int[] rows;
    private final Style style;
    private final int[][] step;
    private final int[] firstInRow;
    private final List<Dot> dots = new ArrayList<>();
    private final List<Gap> gaps = new ArrayList<>();
    private final int straightGaps;
    private final int[][] neighbour;
    private final int[][] gapAt;
    private List<Move> moves;
    private Layout home;

    private Layout(int[] rows, Style style) {
        this.rows = rows;
        this.style = style;
        this.step = style == Style.NER ? NER_SIDES : IDUKKU_SIDES;
        this.firstInRow = new int[rows.length];

        double rowHeight = style == Style.NER ? 2 : Math.sqrt(3);
        for (int r = 0; r < rows.length; r++) {
            firstInRow[r] = dots.size();
            for (int p = 0; p < rows[r]; p++) {
                dots.add(new Dot(dots.size(), r, p, 2 * p - (rows[r] - 1), r * rowHeight));
            }
        }

        neighbour = new int[dots.size()][step.length];
        gapAt = new int[dots.size()][step.length];
        for (int[] row : neighbour) Arrays.fill(row, -1);
        for (int[] row : gapAt) Arrays.fill(row, -1);

        // Looking only right and down meets every pair of neighbours exactly once.
        if (style == Style.NER) {
            for (Dot dot : dots) {
                join(dot, 2);
                join(dot, 4);
            }
            straightGaps = gaps.size();
            for (Dot dot : dots) {
                join(dot, 3);
                join(dot, 5);
            }
            for (int g = straightGaps; g < gaps.size(); g++) {
                Gap gap = gaps.get(g);
                gaps.set(g, new Gap(g, gap.a, gap.sideA, gap.b, gap.sideB, true, rivalOf(gap)));
            }
        } else {
            for (Dot dot : dots) for (int side = 1; side <= 3; side++) join(dot, side);
            straightGaps = gaps.size();
        }
    }

    private int dotAt(Dot from, int side) {
        int row = from.row() + step[side][1];
        if (row < 0 || row >= rows.length) return -1;
        int x = (int) from.x() + step[side][0] + rows[row] - 1;
        return x < 0 || x / 2 >= rows[row] ? -1 : firstInRow[row] + x / 2;
    }

    private void join(Dot dot, int side) {
        int a = dot.index(), b = dotAt(dot, side);
        if (b < 0) return;
        neighbour[a][side] = b;
        neighbour[b][opposite(side)] = a;
        gapAt[a][side] = gapAt[b][opposite(side)] = gaps.size();
        gaps.add(new Gap(gaps.size(), a, side, b, opposite(side), false, -1));
    }

    /** Dot a is at the top of the middle of four dots. The other pair is beside a and below a. */
    private int rivalOf(Gap gap) {
        Dot a = dots.get(gap.a);
        int beside = dotAt(a, gap.sideA == 3 ? 2 : 6), below = dotAt(a, 4);
        return beside < 0 || below < 0 ? -1 : gapAt[beside][gap.sideA == 3 ? 5 : 3];
    }

    /** Reads "1-3-5-3-1". Spaces and commas work too. */
    public static Layout parse(String text) {
        String[] parts = text == null ? new String[0] : text.trim().split("[-,\\s]+");
        int[] rows = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) rows[i] = Integer.parseInt(parts[i]);
        } catch (NumberFormatException e) {
            throw new KolamException("Write how many dots are in each row, like 1-3-5-3-1.");
        }
        return of(rows);
    }

    public static Layout of(int... rows) {
        if (rows.length == 0 || rows.length > MAX_ACROSS) {
            throw new KolamException("Use between 1 and " + MAX_ACROSS + " rows of dots.");
        }
        int total = 0;
        boolean lined = false, staggered = false;
        for (int r = 0; r < rows.length; r++) {
            if (rows[r] < 1 || rows[r] > MAX_ACROSS) {
                throw new KolamException("Each row needs between 1 and " + MAX_ACROSS + " dots.");
            }
            total += rows[r];
            if (r > 0 && (rows[r] - rows[r - 1]) % 2 == 0) lined = true;
            if (r > 0 && (rows[r] - rows[r - 1]) % 2 != 0) staggered = true;
        }
        if (total > MAX_DOTS) {
            throw new KolamException("That is " + total + " dots. The most this can handle is " + MAX_DOTS + ".");
        }
        if (lined && staggered) {
            throw new KolamException("Some rows line up and others are staggered. "
                    + "Use all odd or all even numbers (1-3-5), or change by one each row (4-5-6).");
        }
        return new Layout(rows.clone(), staggered ? Style.IDUKKU : Style.NER);
    }

    public int opposite(int side) {
        return (side + step.length / 2) % step.length;
    }

    /** Angle of a side in radians, measured clockwise from "right", as on a screen. */
    public double angle(int side) {
        return style == Style.NER ? (side - 2) * Math.PI / 4 : (side - 1) * Math.PI / 3;
    }

    /** Every turn and mirror that puts the dots back on the dots. The first one leaves everything in place. */
    public List<Move> moves() {
        if (moves == null) moves = Move.between(this, this);
        return moves;
    }

    /** Every way of laying these dots exactly on top of another layout's dots. Empty if they do not fit. */
    public List<Move> movesTo(Layout other) {
        return equals(other) ? moves() : Move.between(this, other);
    }

    /**
     * Two rows of three and three rows of two are the same dots seen from different sides. This picks one
     * way of writing them down, so that both are filed under the same name.
     */
    public Layout home() {
        if (home != null) return home;
        home = this;
        int turns = style == Style.NER ? 4 : 6;
        for (int turn = 1; turn < turns; turn++) {
            Layout turned = turned(turn * 2 * Math.PI / turns);
            if (turned != null && turned.name().compareTo(home.name()) < 0) home = turned;
        }
        return home;
    }

    private Layout turned(double angle) {
        TreeMap<Long, Integer> count = new TreeMap<>();
        for (Dot d : dots) {
            count.merge(Math.round((d.x() * Math.sin(angle) + d.y() * Math.cos(angle)) * 1000), 1, Integer::sum);
        }
        try {
            Layout turned = of(count.values().stream().mapToInt(Integer::intValue).toArray());
            return Move.between(this, turned).isEmpty() ? null : turned;
        } catch (KolamException e) {
            return null;   // seen from this side, the rows are not a shape we can write down
        }
    }

    public Style style() { return style; }
    public int sides() { return step.length; }
    public List<Dot> dots() { return dots; }

    /** Every gap: first the ones between next-door dots, then the ones in the middle of four. */
    public List<Gap> gaps() { return gaps; }
    public int straightGaps() { return straightGaps; }
    public int slantedGaps() { return gaps.size() - straightGaps; }
    public int[] rows() { return rows.clone(); }

    /** The dot on the other side of a gap, or -1 at the edge of the kolam. */
    public int neighbour(int dot, int side) { return neighbour[dot][side]; }

    public int gapAt(int dot, int side) { return gapAt[dot][side]; }

    public String name() {
        return Arrays.stream(rows).mapToObj(String::valueOf).collect(Collectors.joining("-"));
    }

    @Override public boolean equals(Object o) { return o instanceof Layout l && Arrays.equals(rows, l.rows); }
    @Override public int hashCode() { return Arrays.hashCode(rows); }
    @Override public String toString() { return name(); }
}
