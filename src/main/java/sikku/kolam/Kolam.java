package sikku.kolam;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * A sikku kolam: a layout of dots, plus one yes/no for every gap between them.
 *
 * Yes means the lines cross in that gap, so a line passes from one dot to the next. No means they turn
 * back and stay with their own dot. Everything else (how many lines there are, the order they are drawn in,
 * the symmetry) follows from those answers.
 */
public final class Kolam {

    private final Layout layout;
    private final BitSet crossed;
    private List<Line> lines;

    public Kolam(Layout layout, BitSet crossed) {
        if (crossed.length() > layout.gaps().size()) {
            throw new KolamException("This kolam has more crossings than there are gaps between its dots.");
        }
        for (int g = crossed.nextSetBit(layout.straightGaps()); g >= 0; g = crossed.nextSetBit(g + 1)) {
            int rival = layout.gaps().get(g).rival();
            if (rival >= 0 && crossed.get(rival)) {
                throw new KolamException("In the middle of four dots the lines can only cross one way, not both.");
            }
        }
        this.layout = layout;
        this.crossed = (BitSet) crossed.clone();
    }

    /** A kolam where the lines cross between all next-door dots, which Nagata calls a mat kolam. */
    public static Kolam mat(Layout layout) {
        BitSet all = new BitSet();
        all.set(0, layout.straightGaps());
        return new Kolam(layout, all);
    }

    /**
     * Reads the short code used in links and in the database: the dots, a full stop, then the gaps as
     * hexadecimal digits, four gaps to a digit. 1-3-1.f is five dots with all four gaps crossed. If any lines
     * cross in the middle of four dots, those gaps follow after another full stop.
     */
    public static Kolam read(String code) {
        String[] parts = code == null ? new String[0] : code.strip().split("\\.", -1);
        if (parts.length < 2 || parts.length > 3) {
            throw new KolamException("That is not a kolam code. It should look like 1-3-1.f");
        }
        Layout layout = Layout.parse(parts[0]);
        BitSet crossed = new BitSet(layout.gaps().size());
        readHex(parts[1], 0, layout.straightGaps(), crossed);
        if (parts.length == 3) readHex(parts[2], layout.straightGaps(), layout.slantedGaps(), crossed);
        return new Kolam(layout, crossed);
    }

    private static void readHex(String digits, int from, int gaps, BitSet into) {
        if (digits.length() != digitsFor(gaps)) {
            throw new KolamException("The code does not match its dots. It may have been cut short when it was copied.");
        }
        for (int i = 0; i < digits.length(); i++) {
            int value = Character.digit(digits.charAt(i), 16);
            if (value < 0) throw new KolamException("A kolam code only uses 0-9 and a-f after the full stop.");
            for (int bit = 0; bit < 4; bit++) {
                if ((value & (8 >> bit)) == 0) continue;
                if (4 * i + bit >= gaps) throw new KolamException("The code does not match its dots.");
                into.set(from + 4 * i + bit);
            }
        }
    }

    public String code() {
        return layout.name() + "." + hex(crossed, layout);
    }

    private static int digitsFor(int gaps) {
        return Math.max(1, (gaps + 3) / 4);
    }

    private static String hex(BitSet bits, Layout layout) {
        String straight = hex(bits, 0, layout.straightGaps());
        boolean slanted = bits.length() > layout.straightGaps();
        return slanted ? straight + "." + hex(bits, layout.straightGaps(), layout.slantedGaps()) : straight;
    }

    private static String hex(BitSet bits, int from, int gaps) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digitsFor(gaps); i++) {
            int value = 0;
            for (int bit = 0; bit < 4; bit++) {
                if (4 * i + bit < gaps && bits.get(from + 4 * i + bit)) value |= 8 >> bit;
            }
            out.append(Character.forDigit(value, 16));
        }
        return out.toString();
    }

    /**
     * The same code for a kolam however it has been turned or flipped: of all the codes it could have,
     * the one that comes first alphabetically. Two entries with the same key are the same kolam.
     */
    public String key() {
        Layout home = layout.home();
        String first = null;
        for (Move move : layout.movesTo(home)) {
            String hex = hex(movedGaps(move), home);
            if (first == null || hex.compareTo(first) < 0) first = hex;
        }
        return home.name() + "." + first;
    }

    public Kolam moved(Move move) {
        return new Kolam(move.onto(), movedGaps(move));
    }

    private BitSet movedGaps(Move move) {
        BitSet to = new BitSet(layout.gaps().size());
        for (int g = crossed.nextSetBit(0); g >= 0; g = crossed.nextSetBit(g + 1)) to.set(move.gapTo()[g]);
        return to;
    }

    public Kolam with(int gap, boolean cross) {
        BitSet copy = (BitSet) crossed.clone();
        copy.set(gap, cross);
        return new Kolam(layout, copy);
    }

    /** Switches every one of these gaps: crossed ones turn back, the others cross. */
    public Kolam with(int[] switched) {
        BitSet copy = (BitSet) crossed.clone();
        for (int gap : switched) copy.flip(gap);
        return new Kolam(layout, copy);
    }

    /** False if lines already cross the other way in the middle of the same four dots. */
    public boolean canCross(int gap) {
        int rival = layout.gaps().get(gap).rival();
        return rival < 0 || !crossed.get(rival);
    }

    public boolean crossed(int gap) { return crossed.get(gap); }
    public int crossings() { return crossed.cardinality(); }
    public Layout layout() { return layout; }
    public BitSet gaps() { return (BitSet) crossed.clone(); }

    /**
     * Follows every line until it comes back to where it began.
     *
     * Two of Nagata's drawing rules are enough to do this. A line going round a dot leaves through the next gap
     * that is crossed. And crossing over reverses the turn: clockwise round one dot, anticlockwise round the next.
     */
    public List<Line> lines() {
        if (lines != null) return lines;
        List<Line> found = new ArrayList<>();
        int sides = layout.sides();
        boolean[][] drawn = new boolean[layout.dots().size()][sides];

        for (int dot = 0; dot < drawn.length; dot++) {
            for (int side = 0; side < sides; side++) {
                if (opens(dot, side) && !drawn[dot][side]) found.add(follow(dot, side, drawn));
            }
            if (standsAlone(dot)) found.add(new Line(List.of(new Line.Step(dot, -1, -1, true, sides))));
        }
        lines = List.copyOf(found);
        return lines;
    }

    /** The same count as lines().size(), without keeping the path. The searches need it thousands of times. */
    public int lineCount() {
        if (lines != null) return lines.size();
        int sides = layout.sides(), count = 0;
        boolean[] drawn = new boolean[layout.dots().size() * sides];
        for (int start = 0; start < drawn.length; start++) {
            if (drawn[start] || !opens(start / sides, start % sides)) continue;
            count++;
            int dot = start / sides, side = start % sides;
            boolean clockwise = true;
            do {
                int out = side;
                do out = Math.floorMod(out + (clockwise ? 1 : -1), sides); while (!opens(dot, out));
                drawn[dot * sides + (clockwise ? side : out)] = true;
                dot = layout.neighbour(dot, out);
                side = layout.opposite(out);
                clockwise = !clockwise;
            } while (dot * sides + side != start || !clockwise);
        }
        for (int dot = 0; dot < layout.dots().size(); dot++) if (standsAlone(dot)) count++;
        return count;
    }

    boolean standsAlone(int dot) {
        for (int side = 0; side < layout.sides(); side++) if (opens(dot, side)) return false;
        return true;
    }

    private Line follow(int startDot, int startSide, boolean[][] drawn) {
        List<Line.Step> steps = new ArrayList<>();
        Line.Step step = bend(startDot, startSide, true);
        do {
            steps.add(step);
            drawn[step.dot()][step.stretch()] = true;
            step = after(step);
        } while (step.dot() != startDot || step.in() != startSide || !step.clockwise());
        return new Line(List.copyOf(steps));
    }

    /** What a line does after it comes in through this side of the dot: round the dot, then out at the next crossing. */
    Line.Step bend(int dot, int in, boolean clockwise) {
        int out = in, turned = 0;
        do {
            out = Math.floorMod(out + (clockwise ? 1 : -1), layout.sides());
            turned++;
        } while (!opens(dot, out));
        return new Line.Step(dot, in, out, clockwise, turned);
    }

    Line.Step after(Line.Step step) {
        return bend(layout.neighbour(step.dot(), step.out()), layout.opposite(step.out()), !step.clockwise());
    }

    /** True if a line passes through this side of the dot. */
    boolean opens(int dot, int side) {
        int gap = layout.gapAt(dot, side);
        return gap >= 0 && crossed.get(gap);
    }

    @Override public boolean equals(Object o) {
        return o instanceof Kolam k && k.layout.equals(layout) && k.crossed.equals(crossed);
    }
    @Override public int hashCode() { return 31 * layout.hashCode() + crossed.hashCode(); }
    @Override public String toString() { return code(); }
}
