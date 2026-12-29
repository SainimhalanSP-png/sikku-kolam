package sikku.notebook;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import sikku.kolam.Kolam;
import sikku.kolam.LineCount;
import sikku.kolam.Symmetry;

/** What the first pages of the notebook say about their kolams has to be true. */
class StarterPagesTest {

    private static final List<String> NUMBERS = List.of("no", "one", "two", "three", "four", "five", "six", "seven", "eight");
    private static final Pattern WRITTEN_AS = Pattern.compile("wrote it down as (\\w+) lines? (?:of|with) (\\d+) hand movements");
    private static final Pattern DRAWING = Pattern.compile("drawing ([0-9a-f]{7})");

    record Page(String code, String name, String source, String citation, String notes) {
        @Override public String toString() { return code; }
    }

    static List<Page> pages() throws IOException {
        return rows("/starters.txt").map(f -> new Page(f[0], f[1], f[3], f[4], f[7])).toList();
    }

    private static Stream<String[]> rows(String file) throws IOException {
        try (InputStream in = StarterPagesTest.class.getResourceAsStream(file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> Stream.of(line.split("\\|", -1)).map(String::strip).toArray(String[]::new));
        }
    }

    @ParameterizedTest
    @MethodSource("pages")
    void saysNothingWrongAboutItsKolam(Page page) {
        Kolam kolam = Kolam.read(page.code);
        String words = page.name + ". " + page.notes;
        int lines = kolam.lineCount();

        assertEquals(page.code, kolam.code());
        assertEquals(lines, LineCount.byMatrix(kolam));
        if (words.toLowerCase().contains("one line") || words.contains("one-line")) assertEquals(1, lines);
        if (words.contains("quarter turn")) assertEquals(4, Symmetry.of(kolam).turns());
        if (words.contains("sixth of a turn")) assertEquals(6, Symmetry.of(kolam).turns());
        if (words.contains("two mirrors")) assertEquals(2, Symmetry.of(kolam).mirrors().size());
        Matcher written = WRITTEN_AS.matcher(page.notes);
        if (written.find()) {
            assertEquals(written.group(1), lines < NUMBERS.size() ? NUMBERS.get(lines) : String.valueOf(lines));
            assertEquals(Integer.parseInt(written.group(2)), kolam.lines().stream().mapToInt(line -> line.steps().size()).sum());
        }
    }

    @ParameterizedTest
    @MethodSource("pages")
    void saysWhereItIsFrom(Page page) throws IOException {
        if (page.source.equals("published")) {
            assertTrue(page.citation.contains("https://"), page.citation);
        } else {
            assertTrue(page.citation.isEmpty() && page.notes.endsWith("ot collected from anybody."), page.notes);
        }
        Matcher drawing = DRAWING.matcher(page.citation);
        if (drawing.find()) {
            assertEquals(page.code, rows("/movements.txt").filter(f -> f[0].equals(drawing.group(1))).findFirst().orElseThrow()[1]);
        }
    }

    @Test
    void nothingIsThereTwice() throws IOException {
        List<Page> pages = pages();
        long different = pages.stream().map(page -> Kolam.read(page.code).key() + page.citation).distinct().count();
        assertEquals(40, pages.size());
        assertEquals(40, different);
    }
}
