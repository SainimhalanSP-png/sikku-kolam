package sikku.kolam;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class KolamTest {

    static final String[] LAYOUTS = {
        "1", "2-2", "3-3", "1-3-1", "5-5-5-5-5", "1-3-5-3-1", "1-3-5-7-5-3-1", "2-4-6-4-2", "7-7-7-7-7-7-7",
        "1-2", "1-2-3-4", "3-4-3", "4-5-6-7-6-5-4", "6-7-8-9-8-7-6"
    };

    static Kolam random(Layout layout, Random random) {
        BitSet crossed = new BitSet();
        double share = random.nextDouble();
        for (int g = 0; g < layout.straightGaps(); g++) crossed.set(g, random.nextDouble() < share);
        Kolam kolam = new Kolam(layout, crossed);
        double middles = random.nextBoolean() ? 0 : random.nextDouble() / 2;
        for (int g = layout.straightGaps(); g < layout.gaps().size(); g++) {
            if (kolam.canCross(g) && random.nextDouble() < middles) kolam = kolam.with(g, true);
        }
        return kolam;
    }

    /** Known result for a mat kolam: its lines are the greatest common divisor of rows and columns. */
    @Test
    void matKolamHasGcdLines() {
        for (int rows = 1; rows <= 12; rows++) {
            for (int columns = 1; columns <= 12; columns++) {
                int[] counts = new int[rows];
                java.util.Arrays.fill(counts, columns);
                int expected = BigInteger.valueOf(rows).gcd(BigInteger.valueOf(columns)).intValue();
                assertEquals(expected, Kolam.mat(Layout.of(counts)).lines().size(), rows + " by " + columns);
            }
        }
    }

    @Test
    void dotsThatAreNotConnectedEachGetTheirOwnRing() {
        assertEquals(25, Kolam.read("5-5-5-5-5.0000000000").lines().size());
    }

    @Test
    void fiveDotStarIsOneLine() {
        Kolam star = Kolam.read("1-3-1.f");
        assertEquals(1, star.lines().size());
        // Four trips round the outer dots, and a quarter turn at the middle dot between them.
        assertEquals(8, star.lines().getFirst().steps().size());
    }

    /** Following the lines and the matrix of Silver and Williams are unrelated methods. They have to agree. */
    @Test
    void followingAndMatrixAlwaysAgree() {
        Random random = new Random(7);
        for (String rows : LAYOUTS) {
            Layout layout = Layout.parse(rows);
            for (int i = 0; i < 1500; i++) {
                Kolam kolam = random(layout, random);
                int quick = kolam.lineCount();
                assertEquals(quick, kolam.lines().size(), kolam.code());
                assertEquals(quick, LineCount.byMatrix(kolam), kolam.code());
            }
        }
    }

    /** Every dot is encircled exactly once: the bends around it add up to one full turn. */
    @Test
    void linesGoRoundEveryDotOnce() {
        Random random = new Random(11);
        for (String rows : LAYOUTS) {
            Kolam kolam = random(Layout.parse(rows), random);
            int[] turned = new int[kolam.layout().dots().size()];
            for (Line line : kolam.lines()) {
                for (Line.Step step : line.steps()) turned[step.dot()] += step.turned();
            }
            for (int sides : turned) assertEquals(kolam.layout().sides(), sides, kolam.code());
        }
    }

    /**
     * Sixteen kolams that researchers wrote out as hand movements, see movements.txt. Following the lines has to give
     * exactly the movements they published.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("published")
    void agreesWithPublishedHandMovements(String number, String code, List<String> movements) {
        List<String> found = Kolam.read(code).lines().stream().map(Line::gestures).toList();
        assertEquals(movements.stream().map(KolamTest::fromAnywhere).sorted().toList(),
                found.stream().map(KolamTest::fromAnywhere).sorted().toList());
    }

    static Stream<Arguments> published() throws IOException {
        try (InputStream file = KolamTest.class.getResourceAsStream("/movements.txt")) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.startsWith("#"))
                    .map(line -> line.split(" \\| "))
                    // They also write l or r after some movements. The direction of the hand follows from the rest.
                    .map(f -> Arguments.of(f[0], f[1], List.of(f[2].replaceAll("([td]\\d)[lr]", "$1").split("; "))));
        }
    }

    /** A closed line can be read from any place in either direction. This is the reading that comes first alphabetically. */
    private static String fromAnywhere(String movements) {
        List<String> names = Arrays.asList(movements.split(" "));
        TreeSet<String> readings = new TreeSet<>();
        for (int i = 0; i < names.size(); i++) {
            Collections.rotate(names, 1);
            readings.add(String.join(" ", names));
            readings.add(String.join(" ", names.reversed()));
        }
        return readings.first();
    }

    @Test
    void findsTheSymmetryOfARealKolam() {
        assertEquals("a half turn and 2 mirror lines", Symmetry.of(Kolam.read(KODAIKANAL)).describe());
    }

    /** 41 dots and seven lines, some of them crossing in the middle of four dots. Number 8529b29 in movements.txt. */
    static final String KODAIKANAL = "1-3-5-7-9-7-5-3-1.d913f77bdcfeec27.1200000000000084";

    @Test
    void codeCanBeReadBack() {
        Random random = new Random(3);
        for (String rows : LAYOUTS) {
            Kolam kolam = random(Layout.parse(rows), random);
            assertEquals(kolam, Kolam.read(kolam.code()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1-3-1", "1-3-1.", "1-3-1.ff", "1-3-1.g", "3-3.ff", "hello", "1-3-4.f", "2-2.f.c", "2-2.f.1", "2-2.f.8.8"})
    void refusesDamagedCodes(String code) {
        assertThrows(KolamException.class, () -> Kolam.read(code));
    }

    @Test
    void turningOrFlippingDoesNotChangeTheKeyOrTheLines() {
        Random random = new Random(5);
        for (String rows : LAYOUTS) {
            Kolam kolam = random(Layout.parse(rows), random);
            for (Move move : kolam.layout().movesTo(kolam.layout().home())) {
                assertEquals(kolam.key(), kolam.moved(move).key());
                assertEquals(kolam.lineCount(), kolam.moved(move).lineCount());
            }
        }
    }

    @Test
    void comparingFindsTheBestWayToLayOneOnTheOther() {
        Kolam kolam = Kolam.read("3-3.a4");
        Kolam sideways = kolam.moved(kolam.layout().movesTo(Layout.parse("2-2-2")).getFirst());
        assertTrue(Comparison.of(kolam, sideways).same());
        assertEquals(1, Comparison.of(kolam, sideways.with(2, !sideways.crossed(2))).differentGaps().size());
        assertFalse(Comparison.of(kolam, Kolam.read("1-3-1.f")).sameDots());
    }

    @Test
    void namesTheSixShapes() {
        assertEquals("{circle=0, drop=4, eye=0, door=0, fan=0, diamond=1, other=0}", Shapes.count(Kolam.read("1-3-1.f")).toString());
        assertEquals("{circle=0, drop=0, eye=0, door=4, fan=0, diamond=0, other=0}", Shapes.count(Kolam.read("2-2.f")).toString());
        assertEquals("{circle=1, drop=2, eye=1, door=0, fan=0, diamond=0, other=0}", Shapes.count(Kolam.read("4.c")).toString());
    }

    @Test
    void describesSymmetryInWords() {
        assertEquals("a quarter turn and 4 mirror lines", Symmetry.of(Kolam.read("1-3-1.f")).describe());
        assertEquals("a half turn and 2 mirror lines", Symmetry.of(Kolam.mat(Layout.parse("3-3"))).describe());
        assertEquals("a sixth of a turn and 6 mirror lines", Symmetry.of(Kolam.mat(Layout.parse("2-3-2"))).describe());
        assertEquals("one mirror line, top to bottom", Symmetry.of(Kolam.mat(Layout.parse("1-3-5"))).describe());
        assertEquals("none", Symmetry.of(Kolam.read("1-3-5.400")).describe());
    }
}
