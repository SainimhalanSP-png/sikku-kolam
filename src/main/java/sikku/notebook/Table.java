package sikku.notebook;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import sikku.kolam.Kolam;

/** Writes entries as CSV. */
final class Table {

    private static final String HEADINGS = "number,kolam,code,dots,crossings,lines,name,tamil name,source,citation,"
            + "learnt from,relation,place,district,when learnt,occasion,notes,drawing order,added";

    private Table() {}

    static String of(List<Entry> entries) {
        // The mark at the start tells Excel that the file is UTF-8, so Tamil names survive.
        StringBuilder out = new StringBuilder("\uFEFF").append(HEADINGS).append("\r\n");
        for (Entry e : entries) {
            Object[] row = {e.id(), Kolam.read(e.code()).key(), e.code(), e.dots(), e.crossings(), e.lines(), e.name(),
                e.nameTamil(), e.source(), e.citation(), e.taughtBy(), e.relation(), e.place(), e.district(), e.learnt(),
                e.occasion(), e.notes(), e.strokes(), e.added()};
            out.append(Arrays.stream(row).map(Table::cell).collect(Collectors.joining(","))).append("\r\n");
        }
        return out.toString();
    }

    private static String cell(Object value) {
        if (value == null) return "";
        String text = value.toString();
        // Spreadsheets run cells that start with these as formulas, and anyone can type into a name field.
        if (value instanceof String && !text.isEmpty() && "=+-@\t".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return text.matches("(?s).*[\",\r\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }
}
