package sikku.notebook;

import java.util.Set;
import sikku.kolam.DrawingOrder;
import sikku.kolam.Kolam;
import sikku.web.Refused;

/** What someone filled in on the "add a kolam" page. */
public record Draft(String code, String name, String nameTamil, String source, String citation, String taughtBy,
                    String relation, String credit, String place, String district, String learnt, String occasion,
                    String notes, String strokes, boolean agreed) {

    private static final Set<String> SOURCES = Set.of("told", "seen", "photo", "published", "own");

    /** Trims everything, turns blanks into null and refuses what cannot be saved. */
    Draft checked() {
        Kolam kolam = Kolam.read(code);
        if (kolam.crossings() == 0) throw Refused.badRequest("Draw the kolam first. At the moment every dot has its own ring.");
        if (source == null || !SOURCES.contains(source)) throw Refused.badRequest("Choose how you came to know this kolam.");
        String from = clean(citation, 400, "The source");
        if (source.equals("published") && from == null) throw Refused.badRequest("Write which video, book, paper or website it is from.");
        boolean someoneElse = source.equals("told") || source.equals("seen");
        if (someoneElse && !agreed) {
            throw Refused.badRequest("Ask the person who drew it before adding it here, then tick the box to say they agreed.");
        }
        // A photograph shows the finished kolam, never which way the hand went.
        String order = source.equals("photo") ? null : clean(strokes, 8000, "The drawing order");
        if (order != null) DrawingOrder.read(kolam, order);
        String shown = credit != null && Set.of("name", "relation").contains(credit) ? credit : "none";
        return new Draft(kolam.code(), clean(name, 80, "The name"), clean(nameTamil, 80, "The Tamil name"), source, from,
                someoneElse ? clean(taughtBy, 80, "The person's name") : null,
                someoneElse ? clean(relation, 60, "Who they are to you") : null, shown,
                clean(place, 80, "The place"), clean(district, 60, "The district"), clean(learnt, 40, "The time"),
                clean(occasion, 60, "The occasion"), clean(notes, 2000, "The notes"), order, agreed);
    }

    private static String clean(String text, int longest, String what) {
        if (text == null || text.isBlank()) return null;
        String trimmed = text.strip();
        if (trimmed.length() > longest) throw Refused.badRequest(what + " can be at most " + longest + " characters long.");
        return trimmed;
    }
}
