package sikku.kolam;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The order in which a hand drew a kolam: a list of strokes, where a stroke lasts until the hand is lifted.
 *
 * At a crossing the line always goes straight on, so a stroke is fully described by where it starts, which way it
 * goes round the first dot, and how many dots it passes. 6:2c8 means: come in to dot 6 through its side 2, go round
 * it clockwise, and keep going for 8 dots in all. 4:o is a ring round dot 4. Strokes are separated by spaces.
 */
public final class DrawingOrder {

    private static final Pattern STROKE = Pattern.compile("(\\d{1,3}):(?:(\\d)([ca])(\\d{1,4})|o)");

    private DrawingOrder() {}

    /** Reads the strokes and makes sure that together they draw every part of the kolam exactly once. */
    public static List<Line> read(Kolam kolam, String text) {
        int dots = kolam.layout().dots().size(), sides = kolam.layout().sides();
        boolean[][] drawn = new boolean[dots][sides];
        List<Line> strokes = new ArrayList<>();
        for (String part : text.strip().split("\\s+")) {
            Matcher m = STROKE.matcher(part);
            if (!m.matches() || Integer.parseInt(m.group(1)) >= dots) throw broken();
            int dot = Integer.parseInt(m.group(1));
            List<Line.Step> steps = new ArrayList<>();
            if (m.group(2) == null) {
                if (!kolam.standsAlone(dot)) throw broken();
                steps.add(new Line.Step(dot, -1, -1, true, sides));
            } else {
                int side = Integer.parseInt(m.group(2));
                if (side >= sides || !kolam.opens(dot, side)) throw broken();
                Line.Step step = kolam.bend(dot, side, m.group(3).equals("c"));
                int count = Math.min(Integer.parseInt(m.group(4)), dots * sides);
                for (int i = 0; i < count; i++) {
                    steps.add(step);
                    step = kolam.after(step);
                }
            }
            for (Line.Step step : steps) {
                if (drawn[step.dot()][step.stretch()]) throw new KolamException("That drawing order goes over the same part twice.");
                drawn[step.dot()][step.stretch()] = true;
            }
            strokes.add(new Line(steps));
        }
        int covered = strokes.stream().mapToInt(s -> s.steps().size()).sum();
        int whole = kolam.lines().stream().mapToInt(line -> line.steps().size()).sum();
        if (covered < whole) throw new KolamException("That drawing order stops before the kolam is finished.");
        return strokes;
    }

    private static KolamException broken() {
        return new KolamException("That drawing order does not belong to this kolam.");
    }
}
