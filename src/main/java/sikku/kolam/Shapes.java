package sikku.kolam;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Names the shape the line makes around each dot. When lines only cross between next-door dots on straight rows
 * there are six, and these are the names Gopalan (2024) gives them. Everything else is counted as "other".
 */
public final class Shapes {

    private static final String[] NAMES = {"circle", "drop", "eye", "door", "fan", "diamond", "other"};

    private Shapes() {}

    public static Map<String, Integer> count(Kolam kolam) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String name : NAMES) counts.put(name, 0);
        for (Layout.Dot dot : kolam.layout().dots()) counts.merge(nameAt(kolam, dot.index()), 1, Integer::sum);
        return counts;
    }

    static String nameAt(Kolam kolam, int dot) {
        Layout layout = kolam.layout();
        boolean[] open = new boolean[layout.sides()];
        int count = 0;
        boolean slanted = false;
        for (int side = 0; side < open.length; side++) {
            int gap = layout.gapAt(dot, side);
            if (gap < 0 || !kolam.crossed(gap)) continue;
            open[side] = true;
            count++;
            slanted |= layout.gaps().get(gap).slanted();
        }
        if (count == 0) return "circle";
        if (count == 1) return "drop";
        if (slanted || layout.style() == Layout.Style.IDUKKU) return "other";
        return switch (count) {
            case 2 -> open[0] == open[4] ? "eye" : "door";
            case 3 -> "fan";
            default -> "diamond";
        };
    }
}
