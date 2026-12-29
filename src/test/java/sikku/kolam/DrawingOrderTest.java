package sikku.kolam;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DrawingOrderTest {

    private static final Kolam STAR = Kolam.read("1-3-1.f");

    private static String write(List<Line.Step> steps) {
        Line.Step first = steps.getFirst();
        return first.ring() ? first.dot() + ":o"
                : first.dot() + ":" + first.in() + (first.clockwise() ? "c" : "a") + steps.size();
    }

    @Test
    void theLinesOfAnyKolamCanBeWrittenAndReadBack() {
        Random random = new Random(5);
        for (String rows : KolamTest.LAYOUTS) {
            for (int i = 0; i < 40; i++) {
                Kolam kolam = KolamTest.random(Layout.parse(rows), random);
                String text = kolam.lines().stream().map(line -> write(line.steps())).collect(Collectors.joining(" "));
                assertEquals(kolam.lines(), DrawingOrder.read(kolam, text), kolam.code());
            }
        }
    }

    @Test
    void aHandMayLiftInTheMiddleOfALine() {
        Random random = new Random(6);
        for (int i = 0; i < 200; i++) {
            Kolam kolam = KolamTest.random(Layout.parse("5-5-5-5-5"), random);
            List<String> strokes = new ArrayList<>();
            for (Line line : kolam.lines()) {
                int cut = random.nextInt(line.steps().size());
                if (cut > 0) strokes.add(write(line.steps().subList(0, cut)));
                strokes.add(write(line.steps().subList(cut, line.steps().size())));
            }
            assertEquals(strokes.size(), DrawingOrder.read(kolam, String.join(" ", strokes)).size());
        }
    }

    @Test
    void refusesAnOrderThatStopsHalfway() {
        KolamException e = assertThrows(KolamException.class, () -> DrawingOrder.read(STAR, "0:4c4"));
        assertTrue(e.getMessage().contains("before the kolam is finished"));
    }

    @Test
    void refusesGoingOverTheSamePartTwice() {
        assertEquals(1, DrawingOrder.read(STAR, "0:4c8").size());
        assertThrows(KolamException.class, () -> DrawingOrder.read(STAR, "0:4c9"));
        assertThrows(KolamException.class, () -> DrawingOrder.read(STAR, "0:4c8 0:4a8"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "0:o", "0:2c8", "5:4c8", "0:4x8", "0:9c8", "0:4c8;drop table entry"})
    void refusesWhatDoesNotBelongToTheKolam(String text) {
        assertThrows(KolamException.class, () -> DrawingOrder.read(STAR, text));
    }
}
