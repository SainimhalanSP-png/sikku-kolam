package sikku.kolam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Turns a kolam made of several lines into one that can be drawn without lifting the hand.
 *
 * Changing a single gap can join two lines, split one line or leave the count alone, but it can never change
 * the count by more than one. So a kolam with n lines needs at least n - 1 changes. Nagata (2015) shows that
 * changing a gap where two different lines meet always joins them, and as long as there is more than one line
 * there is always such a gap. So n - 1 changes are also enough.
 */
public final class OneLine {

    public record Change(int gap, boolean cross) {}

    /** fewest is true when no smaller set of changes would do. */
    public record Plan(Kolam result, List<Change> changes, boolean fewest) {}

    private OneLine() {}

    /**
     * The fewest changes, ignoring symmetry. Think of each line as a town and each gap where two lines meet
     * as a road between them: this is Kruskal's algorithm, joining n towns with n - 1 roads.
     */
    public static Plan fewestChanges(Kolam kolam) {
        List<Line> lines = kolam.lines();
        int[][] lineAt = lineAtEachStretch(kolam, lines);
        BitSet choices = choices(kolam);
        List<Layout.Gap> nearestFirst = new ArrayList<>(kolam.layout().gaps());
        nearestFirst.removeIf(gap -> !choices.get(gap.index()));
        nearestFirst.sort(Comparator.comparingDouble(gap -> fromMiddle(kolam.layout(), gap)));

        Groups groups = new Groups(lines.size());
        Kolam result = kolam;
        for (Layout.Gap gap : nearestFirst) {
            boolean crossed = kolam.crossed(gap.index());
            int one = lineBeside(kolam, lineAt, gap.a(), gap.sideA());
            int other = crossed ? lineAt[gap.a()][gap.sideA()] : lineBeside(kolam, lineAt, gap.b(), gap.sideB());
            if (groups.join(one, other)) result = result.with(gap.index(), !crossed);
        }
        return new Plan(result, changes(kolam, result), true);
    }

    /**
     * The gaps this class is willing to change: everything between next-door dots, and crossings in the middle of
     * four dots that are already there. It never adds a new one of those, because they crowd the drawing.
     */
    public static BitSet choices(Kolam kolam) {
        BitSet choices = kolam.gaps();
        choices.set(0, kolam.layout().straightGaps());
        return choices;
    }

    private static double fromMiddle(Layout layout, Layout.Gap gap) {
        Layout.Dot a = layout.dots().get(gap.a()), b = layout.dots().get(gap.b());
        double middle = (layout.rows().length - 1) * (layout.style() == Layout.Style.NER ? 1 : Math.sqrt(3) / 2);
        return Math.hypot((a.x() + b.x()) / 2, (a.y() + b.y()) / 2 - middle);
    }

    /** lineAt[dot][side] is the line that runs clockwise round the dot starting from that side. */
    private static int[][] lineAtEachStretch(Kolam kolam, List<Line> lines) {
        int[][] at = new int[kolam.layout().dots().size()][kolam.layout().sides()];
        for (int[] row : at) Arrays.fill(row, -1);
        for (int i = 0; i < lines.size(); i++) {
            for (Line.Step step : lines.get(i).steps()) {
                if (step.ring()) Arrays.fill(at[step.dot()], i);
                else at[step.dot()][step.clockwise() ? step.in() : step.out()] = i;
            }
        }
        return at;
    }

    /** The line that runs past this side of the dot or, if the gap is crossed, the one arriving there clockwise. */
    private static int lineBeside(Kolam kolam, int[][] lineAt, int dot, int side) {
        int sides = kolam.layout().sides();
        for (int back = 1; back <= sides; back++) {
            int line = lineAt[dot][Math.floorMod(side - back, sides)];
            if (line >= 0) return line;
        }
        throw new IllegalStateException("No line around dot " + dot);
    }

    /**
     * Looks for the fewest changes that leave one line and still look the same after every move in keep.
     *
     * A change has to be repeated wherever the moves carry it, so gaps are changed a whole group at a time.
     * It tries every combination with the smallest number of changes, then every one with the next smallest.
     * On a big kolam that would take too long, so when half the time is gone it stops looking for the best
     * answer and wanders towards any answer instead.
     */
    public static Optional<Plan> keeping(List<Move> keep, Kolam kolam, long milliseconds) {
        Layout layout = kolam.layout();
        BitSet choices = choices(kolam);
        if (whyImpossible(layout, keep, choices).isPresent()) return Optional.empty();

        Kolam start = kolam;
        BitSet needed = needed(layout, keep, choices);
        for (int g = needed.nextSetBit(0); g >= 0; g = needed.nextSetBit(g + 1)) start = start.with(g, true);
        List<int[]> groups = new ArrayList<>(gapGroups(layout, keep));
        groups.removeIf(group -> needed.get(group[0]) || !choices.get(group[0]));
        groups.sort(Comparator.comparingInt(group -> group.length));

        long now = System.currentTimeMillis();
        for (int changes = start.lineCount() - 1; changes <= choices.cardinality(); changes++) {
            Kolam found = withExactly(changes, start, groups, 0, now + milliseconds / 2);
            if (found != null) return Optional.of(new Plan(found, changes(kolam, found), true));
            if (System.currentTimeMillis() > now + milliseconds / 2) break;
        }
        Kolam found = wander(start, groups, now + milliseconds);
        return Optional.ofNullable(found).map(f -> new Plan(f, changes(kolam, f), false));
    }

    private static Kolam withExactly(int changes, Kolam kolam, List<int[]> groups, int from, long stopAt) {
        if (changes == 0) return kolam.lineCount() == 1 ? kolam : null;
        for (int i = from; i < groups.size() && groups.get(i).length <= changes; i++) {
            if (System.currentTimeMillis() > stopAt) return null;
            Kolam found = withExactly(changes - groups.get(i).length, kolam.with(groups.get(i)), groups, i + 1, stopAt);
            if (found != null) return found;
        }
        return null;
    }

    /** Changes groups at random, always accepting fewer lines and now and then accepting one or two more. */
    private static Kolam wander(Kolam start, List<int[]> groups, long stopAt) {
        if (groups.isEmpty()) return null;
        Random random = new Random(start.hashCode());
        Kolam here = start;
        int lines = here.lineCount();
        while (lines > 1) {
            if (System.currentTimeMillis() > stopAt) return null;
            Kolam next = here.with(groups.get(random.nextInt(groups.size())));
            int count = next.lineCount();
            if (count <= lines || random.nextDouble() < Math.exp(1.2 * (lines - count))) {
                here = next;
                lines = count;
            }
        }
        // Undo whatever turned out not to matter.
        for (int[] group : groups) {
            if (here.crossed(group[0]) == start.crossed(group[0])) continue;
            Kolam without = here.with(group);
            if (without.lineCount() == 1) here = without;
        }
        return here;
    }

    /** Gaps that the moves carry onto each other. */
    static List<int[]> gapGroups(Layout layout, List<Move> moves) {
        Groups groups = new Groups(layout.gaps().size());
        for (Move move : moves) {
            for (int g = 0; g < layout.gaps().size(); g++) groups.join(g, move.gapTo()[g]);
        }
        Map<Integer, List<Integer>> members = new LinkedHashMap<>();
        for (int g = 0; g < layout.gaps().size(); g++) {
            members.computeIfAbsent(groups.leader(g), leader -> new ArrayList<>()).add(g);
        }
        return members.values().stream().map(m -> m.stream().mapToInt(Integer::intValue).toArray()).toList();
    }

    private static List<Change> changes(Kolam before, Kolam after) {
        List<Change> changes = new ArrayList<>();
        for (int g = 0; g < before.layout().gaps().size(); g++) {
            if (before.crossed(g) != after.crossed(g)) changes.add(new Change(g, after.crossed(g)));
        }
        return changes;
    }

    /**
     * Some symmetries can never be drawn with one line on some dots, whatever is crossed.
     *
     * Join two dots with a stick wherever the lines cross. A spanning tree is a choice of sticks that connects
     * all the dots without going round in a circle. The kolam is one line exactly when the number of spanning
     * trees is odd (that is when the matrix in LineCount has nullity 1).
     *
     * Take a mirror or a half turn that leaves the kolam alone. It swaps spanning trees in pairs, except for
     * trees it leaves alone, so for an odd number there has to be a tree it leaves alone. In such a tree the
     * dots that do not move are connected to each other directly, or, if every dot moves, one stick is swapped
     * end for end. If the gaps we may choose from have room for neither, there are always at least two lines.
     *
     * For straight rows without crossings in the middle of four dots, Hiremath, Patel, Jem and Kumar prove the same in
     * another way, by counting where the line meets the mirror (IJRASET 14, 2026, doi:10.22214/ijraset.2026.86363).
     */
    public static Optional<String> whyImpossible(Layout layout, List<Move> keep, BitSet choices) {
        for (Move move : keep) {
            if (move.changesNothing() || !move.undoesItself()) continue;
            List<Integer> still = still(layout, move);
            if (still.isEmpty()) {
                if (choices.stream().noneMatch(gap -> move.gapTo()[gap] == gap)) {
                    return Optional.of("The centre of these dots falls in the empty space between four of them. With "
                            + "crossings only between next-door dots, a kolam that looks the same after a half turn "
                            + "always has at least two lines here.");
                }
            } else if (gapsAmong(layout, still, choices).size() < still.size() - 1) {
                return Optional.of("The mirror line runs through " + number(still.size()) + " dots that are not next door to "
                        + "each other. With crossings only between next-door dots, a kolam with that mirror always has "
                        + "at least two lines.");
            }
        }
        return Optional.empty();
    }

    private static String number(int n) {
        String[] words = {"no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten"};
        return n < words.length ? words[n] : String.valueOf(n);
    }

    /** By the same argument, these gaps have to be crossed in any one-line kolam with this symmetry. */
    static BitSet needed(Layout layout, List<Move> keep, BitSet choices) {
        BitSet needed = new BitSet();
        for (Move move : keep) {
            if (move.changesNothing() || !move.undoesItself()) continue;
            List<Integer> still = still(layout, move);
            gapsAmong(layout, still, choices).forEach(needed::set);
            if (still.isEmpty() && !move.mirror()) {
                int[] swapped = choices.stream().filter(gap -> move.gapTo()[gap] == gap).toArray();
                if (swapped.length == 1) needed.set(swapped[0]);
            }
        }
        return needed;
    }

    private static List<Integer> still(Layout layout, Move move) {
        return layout.dots().stream().map(Layout.Dot::index).filter(d -> move.dotTo()[d] == d).toList();
    }

    private static List<Integer> gapsAmong(Layout layout, List<Integer> dots, BitSet choices) {
        return layout.gaps().stream()
                .filter(g -> choices.get(g.index()) && dots.contains(g.a()) && dots.contains(g.b()))
                .map(Layout.Gap::index).toList();
    }

    /** Union-find: keeps track of which things have been joined together. */
    static final class Groups {
        private final int[] parent;

        Groups(int size) {
            parent = new int[size];
            for (int i = 0; i < size; i++) parent[i] = i;
        }

        int leader(int i) {
            while (parent[i] != i) i = parent[i] = parent[parent[i]];
            return i;
        }

        /** Joins the two groups. False if they were already one. */
        boolean join(int a, int b) {
            int one = leader(a), other = leader(b);
            if (one == other) return false;
            parent[other] = one;
            return true;
        }
    }
}
