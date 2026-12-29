package sikku.kolam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One way of turning or flipping a layout so that every dot lands on a dot.
 *
 * dotTo[i] is where dot i ends up, gapTo[g] where gap g ends up. For a turn, degrees is how far it
 * turns clockwise. For a mirror, degrees is the direction of the mirror line (0 is level, 90 upright).
 */
public record Move(Layout onto, boolean mirror, int degrees, int[] dotTo, int[] gapTo) {

    static List<Move> between(Layout from, Layout onto) {
        List<Move> found = new ArrayList<>();
        if (from.style() != onto.style() || from.dots().size() != onto.dots().size()) return found;
        int step = from.style() == Layout.Style.NER ? 90 : 60;
        for (int d = 0; d < 360; d += step) add(found, from, onto, false, d);
        for (int d = 0; d < 180; d += step / 2) add(found, from, onto, true, d);
        return found;
    }

    private static void add(List<Move> found, Layout from, Layout onto, boolean mirror, int degrees) {
        double[] middle = middle(from), target = middle(onto);
        Map<Long, Integer> at = new HashMap<>();
        for (Layout.Dot d : onto.dots()) at.put(key(d.x() - target[0], d.y() - target[1]), d.index());

        double angle = Math.toRadians(mirror ? 2 * degrees : degrees);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        int[] dotTo = new int[from.dots().size()];
        for (Layout.Dot d : from.dots()) {
            double x = d.x() - middle[0], y = d.y() - middle[1];
            if (mirror) y = -y;
            Integer landed = at.get(key(x * cos - y * sin, x * sin + y * cos));
            if (landed == null) return;   // this move does not fit the dots
            dotTo[d.index()] = landed;
        }

        int[] gapTo = new int[from.gaps().size()];
        for (Layout.Gap g : from.gaps()) gapTo[g.index()] = gapBetween(onto, dotTo[g.a()], dotTo[g.b()]);
        found.add(new Move(onto, mirror, degrees, dotTo, gapTo));
    }

    private static double[] middle(Layout layout) {
        return new double[] {
            layout.dots().stream().mapToDouble(Layout.Dot::x).average().orElse(0),
            layout.dots().stream().mapToDouble(Layout.Dot::y).average().orElse(0)
        };
    }

    private static long key(double x, double y) {
        return Math.round(x * 1000) * 1_000_003L + Math.round(y * 1000);
    }

    private static int gapBetween(Layout layout, int a, int b) {
        for (int side = 0; side < layout.sides(); side++) {
            if (layout.neighbour(a, side) == b) return layout.gapAt(a, side);
        }
        throw new IllegalStateException("Neighbours moved apart");
    }

    public boolean changesNothing() {
        return !mirror && degrees == 0;
    }

    /** True if doing it twice puts everything back: mirrors and the half turn. */
    public boolean undoesItself() {
        return mirror || degrees == 180;
    }

    /** Where every dot ends up after this move and then another one. */
    int[] then(Move next) {
        int[] both = new int[dotTo.length];
        for (int i = 0; i < both.length; i++) both[i] = next.dotTo[dotTo[i]];
        return both;
    }

    @Override public boolean equals(Object o) {
        return o instanceof Move m && m.mirror == mirror && m.degrees == degrees && m.onto.equals(onto)
                && Arrays.equals(m.dotTo, dotTo);
    }

    @Override public int hashCode() {
        return 31 * degrees + (mirror ? 1 : 0);
    }

    @Override public String toString() {
        return (mirror ? "mirror " : "turn ") + degrees;
    }
}
