package sikku.kolam;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LayoutTest {

    @ParameterizedTest
    @CsvSource({
        "1,             NER,    1,  0,  0,  8",
        "5-5-5-5-5,     NER,    25, 40, 32, 8",
        "3-3,           NER,    6,  7,  4,  4",
        "1-3-1,         NER,    5,  4,  4,  8",
        "1-3-5-3-1,     NER,    13, 16, 16, 8",
        "1-3-5,         NER,    9,  10, 8,  2",
        "1-2-3,         IDUKKU, 6,  9,  0,  6",
        "3-4-5-4-3,     IDUKKU, 19, 42, 0,  12",
        "4-5-6-7-6-5-4, IDUKKU, 37, 90, 0,  12"
    })
    void countsDotsGapsAndMoves(String rows, Layout.Style style, int dots, int straight, int slanted, int moves) {
        Layout layout = Layout.parse(rows);
        assertEquals(style, layout.style());
        assertEquals(dots, layout.dots().size());
        assertEquals(straight, layout.straightGaps());
        assertEquals(slanted, layout.slantedGaps());
        assertEquals(moves, layout.moves().size());
    }

    @Test
    void everyGapIsSeenTheSameWayFromBothDots() {
        for (String rows : new String[] {"5-5-5-5-5", "1-3-5-7-5-3-1", "4-5-6-7-6-5-4", "2-4-4-2", "7-6-7"}) {
            Layout layout = Layout.parse(rows);
            for (Layout.Gap gap : layout.gaps()) {
                assertEquals(gap.b(), layout.neighbour(gap.a(), gap.sideA()));
                assertEquals(gap.a(), layout.neighbour(gap.b(), gap.sideB()));
                Layout.Dot a = layout.dots().get(gap.a()), b = layout.dots().get(gap.b());
                double distance = gap.slanted() ? 2 * Math.sqrt(2) : 2;
                assertEquals(distance, Math.hypot(a.x() - b.x(), a.y() - b.y()), 1e-9);
                assertEquals(Math.cos(layout.angle(gap.sideA())), (b.x() - a.x()) / distance, 1e-9);
                assertEquals(Math.sin(layout.angle(gap.sideA())), (b.y() - a.y()) / distance, 1e-9);
            }
        }
    }

    @Test
    void rivalsMeetAtTheSameSpot() {
        for (String rows : new String[] {"5-5-5-5-5", "1-3-5-7-5-3-1", "2-4-4-2"}) {
            Layout layout = Layout.parse(rows);
            for (Layout.Gap gap : layout.gaps()) {
                if (gap.rival() < 0) continue;
                Layout.Gap rival = layout.gaps().get(gap.rival());
                assertEquals(gap.index(), rival.rival());
                assertEquals(layout.dots().get(gap.a()).x() + layout.dots().get(gap.b()).x(),
                        layout.dots().get(rival.a()).x() + layout.dots().get(rival.b()).x());
                assertEquals(layout.dots().get(gap.a()).y() + layout.dots().get(gap.b()).y(),
                        layout.dots().get(rival.a()).y() + layout.dots().get(rival.b()).y());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a-b", "0-1", "1-3-4", "99", "25-25-25-25-25-25-25-25-25-25-25-25-25-25-25-25-25"})
    void refusesLayoutsThatCannotBeDrawn(String rows) {
        assertThrows(KolamException.class, () -> Layout.parse(rows));
    }

    @ParameterizedTest
    @CsvSource({"3-3, 2-2-2", "1-3-5, 5-3-1", "1-2-3, 3-2-1", "4-4-4-4-4-4, 6-6-6-6"})
    void sameDotsSeenFromAnotherSideShareAHome(String one, String other) {
        assertEquals(Layout.parse(one).home(), Layout.parse(other).home());
        assertFalse(Layout.parse(one).movesTo(Layout.parse(other)).isEmpty());
    }

    @Test
    void differentDotsDoNotFitOnEachOther() {
        assertTrue(Layout.parse("5-5-5-5-5").movesTo(Layout.parse("1-3-5-7-5-3-1")).isEmpty());
        assertTrue(Layout.parse("3-3").movesTo(Layout.parse("6")).isEmpty());
    }
}
