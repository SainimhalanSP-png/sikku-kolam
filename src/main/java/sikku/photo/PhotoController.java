package sikku.photo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import sikku.kolam.Layout;
import sikku.web.Refused;

/** Reads the lines from a photograph. The picture itself is not kept. */
@RestController
@RequestMapping("/api")
class PhotoController {

    record Answer(String code, List<Integer> doubtful) {}

    /** dots is a list of numbers: across and down for each dot in turn, as parts of the picture's width and height. */
    @PostMapping("/photo")
    Answer read(@RequestParam MultipartFile picture, @RequestParam String rows, @RequestParam double[] dots,
                @RequestParam(defaultValue = "false") boolean middles) throws IOException {
        Layout layout = Layout.parse(rows);
        if (dots.length != 2 * layout.dots().size()) throw Refused.badRequest("Show where every dot is first.");
        BufferedImage image = Pictures.open(picture.getBytes());
        double[][] at = new double[dots.length / 2][];
        for (int i = 0; i < at.length; i++) {
            double x = dots[2 * i], y = dots[2 * i + 1];
            if (!(x >= 0 && x <= 1 && y >= 0 && y <= 1)) throw Refused.badRequest("Some of the dots are outside the picture. Move the marks, or use a photo with the whole kolam in it.");
            at[i] = new double[] {x * image.getWidth(), y * image.getHeight()};
        }
        LineReader.Reading reading = LineReader.read(image, layout, at, middles && layout.style() == Layout.Style.NER);
        return new Answer(reading.kolam().code(), reading.doubtful());
    }
}
