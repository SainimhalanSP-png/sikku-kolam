package sikku.photo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import sikku.kolam.Kolam;
import sikku.kolam.Layout;
import sikku.web.Refused;

/**
 * Reads from a photograph where the lines of a kolam cross, once somebody has shown where the dots are.
 *
 * Between two neighbouring dots there are only two possibilities. If the lines cross, there is powder exactly halfway
 * and nothing on either side of it. If they turn back, there is a line on each side and bare floor halfway. So walking
 * from one dot to the other and looking for powder on the way is enough. Distances are measured in "units": one unit
 * is half the way between two dots.
 */
final class LineReader {

    record Reading(Kolam kolam, List<Integer> doubtful) {}

    private static final double UNIT = 22;          // the picture is made so big that one unit is this many pixels
    private static final double SURE = .38;         // smaller differences than this are worth a second look
    private static final double FAINTEST = 9;       // how far a line must stand out from the floor, out of 255

    private final Layout layout;
    private final double[][] at;                    // where each dot is
    private final int width, height;
    private final float[] powder;                   // 0 for bare floor, about 1 for a clear line

    private LineReader(Layout layout, BufferedImage picture, double[][] dots) {
        this.layout = layout;
        double unit = unit(layout, dots);
        if (unit < 5) throw Refused.badRequest("The dots are too close together in this picture. Move closer or cut away the edges.");
        double scale = Math.min(1, UNIT / unit);
        BufferedImage small = Pictures.scaled(picture, scale);
        width = small.getWidth();
        height = small.getHeight();
        at = new double[dots.length][];
        for (int i = 0; i < dots.length; i++) {
            at[i] = new double[] {dots[i][0] * width / picture.getWidth(), dots[i][1] * height / picture.getHeight()};
        }
        powder = powder(small.getRGB(0, 0, width, height, null, 0, width), unit * scale);
        for (double[] dot : at) settle(dot, unit * scale);
    }

    /** Nobody puts a mark exactly on a dot. Move it to the middle of the powder dot under it, if there is one. */
    private void settle(double[] dot, double unit) {
        double best = 0, x = dot[0], y = dot[1];
        int reach = (int) Math.round(unit * .24), size = Math.max(1, (int) Math.round(unit * .09));
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int left = (int) dot[0] + dx, top = (int) dot[1] + dy;
                if (Math.hypot(dx, dy) > reach || left < size || top < size || left >= width - size || top >= height - size) continue;
                double sum = 0;
                for (int v = -size; v <= size; v++) {
                    for (int u = -size; u <= size; u++) sum += powder[(top + v) * width + left + u];
                }
                sum *= 1 - .4 * Math.hypot(dx, dy) / unit;
                if (sum > best) {
                    best = sum;
                    x = left;
                    y = top;
                }
            }
        }
        if (best < .4 * (2 * size + 1) * (2 * size + 1)) return;
        dot[0] = x;
        dot[1] = y;
    }

    /** dots holds the place of every dot of the layout in the picture, in pixels. */
    static Reading read(BufferedImage picture, Layout layout, double[][] dots, boolean alsoInTheMiddle) {
        return new LineReader(layout, picture, dots).read(alsoInTheMiddle);
    }

    private Reading read(boolean alsoInTheMiddle) {
        BitSet crossed = new BitSet();
        List<Integer> doubtful = new ArrayList<>();
        if (alsoInTheMiddle) readMiddles(crossed, doubtful);
        for (Layout.Gap gap : layout.gaps()) {
            if (gap.slanted()) continue;
            double difference = halfway(gap) - beside(gap, nextToMiddle(gap, crossed));
            if (difference > 0) crossed.set(gap.index());
            if (Math.abs(difference) < SURE) doubtful.add(gap.index());
        }
        return new Reading(new Kolam(layout, crossed), doubtful);
    }

    private double halfway(Layout.Gap gap) {
        double most = 0, either = layout.style() == Layout.Style.NER ? .12 : .06;
        for (double t = 1 - either; t <= 1 + either + 1e-9; t += .06) {
            for (double aside = -.18; aside <= .181; aside += .06) most = Math.max(most, along(at[gap.a()], at[gap.b()], t, aside));
        }
        return most;
    }

    /**
     * If the lines turn back, there is one on each side, so the fainter of the two counts most. That way a crossing
     * that sits a little too close to one of its dots is still read as a crossing.
     *
     * A line on its way to the middle of four dots swings wide and may look as if it were halfway. But then the other
     * dot still has its own line, which it would not have if the lines crossed here.
     */
    private double beside(Layout.Gap gap, boolean nextToMiddle) {
        double from = layout.style() == Layout.Style.NER ? .36 : .46, until = layout.style() == Layout.Style.NER ? .76 : .8;
        double one = strongest(at[gap.a()], at[gap.b()], from, until), other = strongest(at[gap.b()], at[gap.a()], from, until);
        return nextToMiddle ? 1.1 * Math.max(one, other) : .7 * Math.min(one, other) + .3 * Math.max(one, other);
    }

    private boolean nextToMiddle(Layout.Gap gap, BitSet crossed) {
        for (int dot : new int[] {gap.a(), gap.b()}) {
            int towards = dot == gap.a() ? gap.sideA() : gap.sideB();
            for (int turn : new int[] {1, layout.sides() - 1}) {
                int slanted = layout.gapAt(dot, (towards + turn) % layout.sides());
                if (slanted >= 0 && crossed.get(slanted)) return true;
            }
        }
        return false;
    }

    /**
     * The middle of four dots is normally bare. If there is powder, two dots facing each other share a line there. It
     * is the pair without a line between them and the middle, because their loops are open on that side.
     */
    private void readMiddles(BitSet crossed, List<Integer> doubtful) {
        for (Layout.Gap gap : layout.gaps()) {
            if (!gap.slanted() || gap.rival() < gap.index()) continue;
            Layout.Gap other = layout.gaps().get(gap.rival());
            double middle = 0;
            for (double t = .9; t <= 1.101; t += .05) {
                for (double aside = -.12; aside <= .121; aside += .04) middle = Math.max(middle, along(at[gap.a()], at[gap.b()], t, aside));
            }
            if (middle < .5) continue;
            double here = between(gap), there = between(other);
            int open = (here < there ? gap : other).index();
            crossed.set(open);
            if (Math.abs(here - there) < SURE || middle < .7) doubtful.add(open);
        }
    }

    private double between(Layout.Gap gap) {
        double[] a = at[gap.a()], b = at[gap.b()];
        return (strongest(a, b, .3, .66) + strongest(b, a, .3, .66)) / 2;
    }

    /** The clearest line met on the way from one dot towards another. */
    private double strongest(double[] a, double[] b, double from, double until) {
        double most = 0;
        for (double t = from; t <= until + 1e-9; t += .04) {
            most = Math.max(most, (along(a, b, t, -.08) + along(a, b, t, 0) + along(a, b, t, .08)) / 3);
        }
        return most;
    }

    /** Powder at t units from a towards b (which is at 2), and a little to one side. */
    private double along(double[] a, double[] b, double t, double aside) {
        double dx = (b[0] - a[0]) / 2, dy = (b[1] - a[1]) / 2;
        double x = a[0] + t * dx - aside * dy, y = a[1] + t * dy + aside * dx;
        int left = (int) Math.floor(x), top = (int) Math.floor(y);
        if (left < 0 || top < 0 || left + 1 >= width || top + 1 >= height) return 0;
        double u = x - left, v = y - top;
        int i = top * width + left;
        return (powder[i] * (1 - u) + powder[i + 1] * u) * (1 - v) + (powder[i + width] * (1 - u) + powder[i + width + 1] * u) * v;
    }

    // ---- Telling powder from floor ----

    /**
     * How much each pixel differs in colour from the floor around it. Powder can be any colour, and the floor can be
     * lighter on one side, so there is no fixed colour to look for. The floor is the average of the neighbourhood, taken
     * a second time without the pixels that stood out the first time.
     */
    private float[] powder(int[] rgb, double unit) {
        int around = (int) Math.round(unit * 2.2);
        float[][] colour = new float[3][rgb.length];
        for (int i = 0; i < rgb.length; i++) {
            for (int c = 0; c < 3; c++) colour[c][i] = rgb[i] >> 16 - 8 * c & 255;
        }
        float[] all = new float[rgb.length];
        Arrays.fill(all, 1);
        float[] far = distance(colour, all, around);
        float[] usual = average(far, all, around);
        float[] floor = new float[rgb.length];
        for (int i = 0; i < floor.length; i++) floor[i] = far[i] <= usual[i] ? 1 : 0;
        far = distance(colour, floor, around);
        far = average(far, all, Math.max(1, (int) Math.round(unit * .07)));

        // Scale it so that a clear line comes out near 1. Look only where the kolam is.
        List<Float> seen = new ArrayList<>();
        for (Layout.Gap gap : layout.gaps()) {
            double[] a = at[gap.a()], b = at[gap.b()];
            float most = 0;
            for (double t = .3; t <= 1.7; t += .05) {
                int x = (int) (a[0] + t * (b[0] - a[0]) / 2), y = (int) (a[1] + t * (b[1] - a[1]) / 2);
                if (x >= 0 && y >= 0 && x < width && y < height) most = Math.max(most, far[y * width + x]);
            }
            if (!gap.slanted()) seen.add(most);
        }
        seen.sort(null);
        float clear = seen.isEmpty() ? 0 : seen.get(seen.size() / 2);
        if (clear < FAINTEST) throw Refused.badRequest("No lines stand out between these dots. Check that the marks are on the dots, or try a clearer photo.");
        for (int i = 0; i < far.length; i++) far[i] = Math.min(1.25f, far[i] / clear);
        return far;
    }

    private float[] distance(float[][] colour, float[] counted, int around) {
        float[] sum = new float[counted.length];
        for (float[] one : colour) {
            float[] usual = average(one, counted, around);
            for (int i = 0; i < sum.length; i++) sum[i] += (one[i] - usual[i]) * (one[i] - usual[i]);
        }
        for (int i = 0; i < sum.length; i++) sum[i] = (float) Math.sqrt(sum[i]);
        return sum;
    }

    /** Average over a square around every pixel, counting some pixels more than others. Running totals make it quick. */
    private float[] average(float[] values, float[] weights, int around) {
        double[] total = new double[(width + 1) * (height + 1)], weight = new double[total.length];
        for (int y = 0; y < height; y++) {
            double row = 0, rowWeight = 0;
            for (int x = 0; x < width; x++) {
                int i = y * width + x, at = (y + 1) * (width + 1) + x + 1;
                row += values[i] * weights[i];
                rowWeight += weights[i];
                total[at] = total[at - width - 1] + row;
                weight[at] = weight[at - width - 1] + rowWeight;
            }
        }
        float[] result = new float[values.length];
        for (int y = 0; y < height; y++) {
            int top = Math.max(0, y - around) * (width + 1), bottom = Math.min(height, y + around + 1) * (width + 1);
            for (int x = 0; x < width; x++) {
                int left = Math.max(0, x - around), right = Math.min(width, x + around + 1);
                double w = weight[bottom + right] - weight[bottom + left] - weight[top + right] + weight[top + left];
                double v = total[bottom + right] - total[bottom + left] - total[top + right] + total[top + left];
                result[y * width + x] = w < .5 ? values[y * width + x] : (float) (v / w);
            }
        }
        return result;
    }

    /** Half the usual distance between two neighbouring dots, in pixels. */
    private static double unit(Layout layout, double[][] dots) {
        double[] apart = layout.gaps().stream().filter(gap -> !gap.slanted())
                .mapToDouble(gap -> Math.hypot(dots[gap.a()][0] - dots[gap.b()][0], dots[gap.a()][1] - dots[gap.b()][1]) / 2)
                .sorted().toArray();
        return apart.length == 0 ? 0 : apart[apart.length / 2];
    }
}
