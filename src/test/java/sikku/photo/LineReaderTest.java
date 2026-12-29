package sikku.photo;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sikku.kolam.Kolam;
import sikku.kolam.Layout;
import sikku.web.Refused;

class LineReaderTest {

    /** A kolam drawn by hand on a stone floor, photographed by Arivumathi (Wikimedia Commons, CC BY-SA 4.0). */
    @Test
    void readsAPhotographOfARealFloor() throws IOException {
        double[][] dots = {
            {507, 226}, {632, 226},
            {409, 356}, {536, 356}, {644, 363}, {739, 361},
            {254, 500}, {412, 493}, {538, 490}, {654, 488}, {754, 490}, {893, 484},
            {404, 638}, {533, 636}, {634, 633}, {745, 634},
            {529, 793}, {648, 776}};
        try (InputStream file = getClass().getResourceAsStream("/static/img/stone-floor.jpg")) {
            LineReader.Reading reading = LineReader.read(Pictures.open(file.readAllBytes()), Layout.parse("2-4-6-4-2"), dots, false);
            assertEquals("2-4-6-4-2.ffffff8", reading.kolam().code());
            assertEquals(1, reading.kolam().lines().size());
        }
    }

    /** Any powder on any floor, seen from an angle, with grain in the picture and marks that are a little off. */
    @ParameterizedTest
    @ValueSource(strings = {"5-5-5-5-5", "1-3-5-7-5-3-1", "3-4-5-4-3"})
    void readsDrawnKolams(String rows) {
        Layout layout = Layout.parse(rows);
        Random random = new Random(rows.hashCode());
        for (int i = 0; i < 8; i++) {
            BitSet crossed = new BitSet();
            for (Layout.Gap gap : layout.gaps()) if (!gap.slanted()) crossed.set(gap.index(), random.nextInt(5) < 3);
            Kolam kolam = new Kolam(layout, crossed);
            Camera camera = new Camera(layout, random);
            double[][] marks = layout.dots().stream()
                    .map(dot -> camera.see(dot.x() + random.nextDouble(-.07, .07), dot.y() + random.nextDouble(-.07, .07)))
                    .toArray(double[][]::new);
            assertEquals(kolam, LineReader.read(photograph(kolam, camera, random), layout, marks, false).kolam());
        }
    }

    @Test
    void saysSoWhenThereIsNothingToRead() {
        Layout layout = Layout.parse("3-3-3");
        Camera camera = new Camera(layout, new Random(1));
        double[][] marks = layout.dots().stream().map(dot -> camera.see(dot.x(), dot.y())).toArray(double[][]::new);
        assertThrows(Refused.class, () -> LineReader.read(new BufferedImage(800, 800, BufferedImage.TYPE_INT_RGB), layout, marks, false));
    }

    private static final class Camera {
        final double unit, turn, lean, middle;

        Camera(Layout layout, Random random) {
            double height = layout.dots().getLast().y();
            double width = layout.dots().stream().mapToDouble(Layout.Dot::x).max().orElseThrow() * 2;
            unit = 560 / Math.max(width, height);
            turn = random.nextDouble(-.3, .3);
            lean = random.nextDouble(-.03, .03);
            middle = height / 2;
        }

        double[] see(double x, double y) {
            y -= middle;
            double u = x * Math.cos(turn) - y * Math.sin(turn), v = .9 * (x * Math.sin(turn) + y * Math.cos(turn)), w = 1 + lean * v;
            return new double[] {400 + unit * u / w, 400 + unit * v / w};
        }
    }

    private static BufferedImage photograph(Kolam kolam, Camera camera, Random random) {
        BufferedImage picture = new BufferedImage(800, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(List.of(new Color(0x6d675f), new Color(0x8b2f22), new Color(0x4a4d50)).get(random.nextInt(3)));
        g.fillRect(0, 0, 800, 800);
        g.setColor(List.of(new Color(0xf4f1ea), new Color(0xf0c840), new Color(0xe6a5c0)).get(random.nextInt(3)));
        g.setStroke(new BasicStroke((float) (camera.unit * random.nextDouble(.12, .24)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Layout layout = kolam.layout();
        for (Layout.Dot dot : layout.dots()) {
            double[] at = camera.see(dot.x(), dot.y());
            g.fill(new Ellipse2D.Double(at[0] - 3, at[1] - 3, 6, 6));
            g.draw(loop(kolam, dot, camera));
        }
        g.dispose();
        for (int y = 0; y < 800; y++) {
            for (int x = 0; x < 800; x++) {
                int grain = random.nextInt(-14, 15) - x / 20, rgb = picture.getRGB(x, y), dusty = 0;
                for (int shift = 0; shift <= 16; shift += 8) dusty |= Math.clamp((rgb >> shift & 255) + grain, 0, 255) << shift;
                picture.setRGB(x, y, dusty);
            }
        }
        return picture;
    }

    /** Round one dot: out to the halfway point where the lines cross, and close to the dot where they turn back. */
    private static Path2D loop(Kolam kolam, Layout.Dot dot, Camera camera) {
        Layout layout = kolam.layout();
        boolean straight = layout.style() == Layout.Style.NER;
        int sides = straight ? 4 : 6;
        double[][] at = new double[sides][];
        for (int s = 0; s < sides; s++) {
            double angle = straight ? s * Math.PI / 2 : (s + .5) * Math.PI / 3;
            int gap = layout.gapAt(dot.index(), straight ? 2 * s : s);
            double far = gap >= 0 && kolam.crossed(gap) ? 1 : straight ? .52 : .6;
            at[s] = new double[] {dot.x() + far * Math.sin(angle), dot.y() - far * Math.cos(angle)};
        }
        Path2D path = new Path2D.Double();
        double[] first = camera.see(at[0][0], at[0][1]);
        path.moveTo(first[0], first[1]);
        for (int s = 0; s < sides; s++) {
            double[] before = at[(s + sides - 1) % sides], from = at[s], to = at[(s + 1) % sides], after = at[(s + 2) % sides];
            double[] one = camera.see(from[0] + (to[0] - before[0]) / 5, from[1] + (to[1] - before[1]) / 5);
            double[] two = camera.see(to[0] - (after[0] - from[0]) / 5, to[1] - (after[1] - from[1]) / 5);
            double[] end = camera.see(to[0], to[1]);
            path.curveTo(one[0], one[1], two[0], two[1], end[0], end[1]);
        }
        path.closePath();
        return path;
    }
}
