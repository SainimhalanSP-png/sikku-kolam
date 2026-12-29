package sikku.kolam;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class OneLineTest {

    @Test
    void alwaysReachesOneLineInTheFewestChanges() {
        Random random = new Random(1);
        for (String rows : KolamTest.LAYOUTS) {
            Layout layout = Layout.parse(rows);
            for (int i = 0; i < 300; i++) {
                Kolam kolam = KolamTest.random(layout, random);
                OneLine.Plan plan = OneLine.fewestChanges(kolam);
                assertEquals(1, plan.result().lineCount(), kolam.code());
                assertEquals(kolam.lineCount() - 1, plan.changes().size(), kolam.code());
            }
        }
    }

    /**
     * Checks the claim behind fewestChanges on all 4096 kolams of nine dots: starting from every one-line
     * kolam and changing one gap at a time, a kolam with n lines is first reached after n - 1 changes.
     */
    @Test
    void noShorterWayExistsOnNineDots() {
        Layout layout = Layout.parse("3-3-3");
        int all = 1 << layout.straightGaps();
        int[] distance = new int[all];
        Arrays.fill(distance, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int bits = 0; bits < all; bits++) {
            if (kolam(layout, bits).lineCount() == 1) {
                distance[bits] = 0;
                queue.add(bits);
            }
        }
        while (!queue.isEmpty()) {
            int bits = queue.remove();
            for (int g = 0; g < layout.straightGaps(); g++) {
                int next = bits ^ (1 << g);
                if (distance[next] < 0) {
                    distance[next] = distance[bits] + 1;
                    queue.add(next);
                }
            }
        }
        for (int bits = 0; bits < all; bits++) assertEquals(kolam(layout, bits).lineCount() - 1, distance[bits]);
    }

    private static Kolam kolam(Layout layout, long bits) {
        return new Kolam(layout, BitSet.valueOf(new long[] {bits}));
    }

    private static final String[] SMALL = {
        "2-2", "3-3", "4-4", "3-3-3", "4-4-4", "5-5-5", "4-4-4-4", "5-5-5-5-5", "6-6-6-6-6-6", "1-3-1", "1-3-5",
        "1-3-5-3-1", "2-4-4-2", "3-5-5-5-3", "1-2", "1-2-1", "1-2-3", "2-3-2", "3-4-3", "1-2-3-2-1", "2-3-4-3-2",
        "3-4-5-4-3", "4-5-6-7-6-5-4"
    };

    /**
     * whyImpossible rests on an argument about spanning trees. Here it is checked the slow way: for every
     * symmetry these layouts can have, try every kolam with that symmetry and see whether one is a single line.
     */
    @Test
    void impossibleSymmetriesReallyAreImpossible() {
        tryEverything(false);
    }

    @Test
    void theSameHoldsWithCrossingsInTheMiddleOfFourDots() {
        tryEverything(true);
    }

    private static void tryEverything(boolean middles) {
        int checked = 0, impossible = 0;
        for (String rows : SMALL) {
            Layout layout = Layout.parse(rows);
            for (Symmetry part : new Symmetry(layout.moves()).parts()) {
                BitSet choices = new BitSet();
                List<int[]> groups = new ArrayList<>();
                for (int[] group : OneLine.gapGroups(layout, part.kept())) {
                    boolean slanted = group[0] >= layout.straightGaps();
                    if (slanted && (!middles || meetsItself(layout, group))) continue;
                    groups.add(group);
                    for (int gap : group) choices.set(gap);
                }
                if (groups.size() > 15) continue;
                BitSet needed = OneLine.needed(layout, part.kept(), choices);
                boolean possible = false;
                for (int choice = 0; choice < 1 << groups.size(); choice++) {
                    Kolam kolam = pick(layout, groups, choice);
                    if (kolam == null || kolam.lineCount() != 1) continue;
                    possible = true;
                    BitSet missing = (BitSet) needed.clone();
                    missing.andNot(kolam.gaps());
                    assertTrue(missing.isEmpty(), rows + " " + part.kept());
                }
                // Here, unlike on the site, both ways of crossing in the middle of four dots are open to choose.
                // If the argument asks for both at once, that is impossible too.
                boolean allowed = OneLine.whyImpossible(layout, part.kept(), choices).isEmpty()
                        && !meetsItself(layout, needed.stream().toArray());
                assertEquals(possible, allowed, rows + " " + part.kept());
                checked++;
                if (!possible) impossible++;
            }
        }
        System.out.println(checked + " symmetries tried in full, " + impossible + " of them impossible with one line"
                + (middles ? " (with crossings in the middle of four dots)" : ""));
        assertTrue(checked > 80);
    }

    private static boolean meetsItself(Layout layout, int[] group) {
        for (int one : group) for (int other : group) if (layout.gaps().get(one).rival() == other) return true;
        return false;
    }

    private static Kolam pick(Layout layout, List<int[]> groups, int choice) {
        BitSet crossed = new BitSet();
        for (int i = 0; i < groups.size(); i++) {
            if ((choice >> i & 1) == 1) for (int gap : groups.get(i)) crossed.set(gap);
        }
        for (int g = crossed.nextSetBit(layout.straightGaps()); g >= 0; g = crossed.nextSetBit(g + 1)) {
            int rival = layout.gaps().get(g).rival();
            if (rival >= 0 && crossed.get(rival)) return null;
        }
        return new Kolam(layout, crossed);
    }

    @Test
    void keepsTheSymmetryWhenItCan() {
        for (String rows : new String[] {"5-5-5-5-5", "1-3-5-7-5-3-1", "9-9-9-9-9-9-9-9-9", "4-5-6-7-6-5-4", "15-15-15-15-15-15-15"}) {
            Kolam mat = Kolam.mat(Layout.parse(rows));
            for (Symmetry part : Symmetry.of(mat).parts()) {
                Optional<OneLine.Plan> plan = OneLine.keeping(part.kept(), mat, 600);
                if (OneLine.whyImpossible(mat.layout(), part.kept(), OneLine.choices(mat)).isPresent()) {
                    assertTrue(plan.isEmpty());
                    continue;
                }
                assertTrue(plan.isPresent(), rows + " " + part.kept());
                Kolam result = plan.get().result();
                assertEquals(1, result.lineCount());
                assertTrue(Symmetry.of(result).kept().containsAll(part.kept()));
            }
        }
    }
}
