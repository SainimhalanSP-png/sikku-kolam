package sikku.photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import sikku.web.Refused;

/** Opens uploaded pictures safely. */
public final class Pictures {

    private static final int LONGEST = 1600;
    private static final long MOST_PIXELS = 40_000_000;

    private Pictures() {}

    /**
     * Draws the picture again from its pixels and returns that as a new JPEG. Nothing else in the file survives,
     * which matters because phones hide the exact location inside a photo.
     */
    public static byte[] clean(byte[] file) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(open(file), "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw unreadable();
        }
    }

    /**
     * At most 1600 pixels on the long side. The size is checked before the picture is unpacked into memory, and only one
     * is unpacked at a time, because the largest ones need 160 MB for a moment.
     */
    public static synchronized BufferedImage open(byte[] file) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw unreadable();
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if ((long) width * height > MOST_PIXELS) throw Refused.badRequest("That picture has too many pixels. Try a smaller one.");
                return shrink(reader.read(0));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof Refused refused) throw refused;
            throw unreadable();
        }
    }

    private static BufferedImage shrink(BufferedImage picture) {
        return scaled(picture, Math.min(1, (double) LONGEST / Math.max(picture.getWidth(), picture.getHeight())));
    }

    /** A smaller copy on a white ground. Halving step by step keeps thin lines from disappearing. */
    static BufferedImage scaled(BufferedImage picture, double scale) {
        int width = Math.max(1, (int) Math.round(picture.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(picture.getHeight() * scale));
        BufferedImage now = picture;
        do {
            int w = Math.max(width, now.getWidth() / 2), h = Math.max(height, now.getHeight() / 2);
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(now, 0, 0, w, h, Color.WHITE, null);
            g.dispose();
            now = next;
        } while (now.getWidth() != width || now.getHeight() != height);
        return now;
    }

    private static Refused unreadable() {
        return Refused.badRequest("That file could not be opened as a picture. Use a JPEG or PNG.");
    }
}
