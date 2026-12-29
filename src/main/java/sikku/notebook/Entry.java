package sikku.notebook;

import java.time.LocalDate;
import sikku.people.Visitor;

/** One person's record of one kolam. */
public record Entry(
        long id, long kolamId, String code, String layout, String style, int dots, int crossings, int lines,
        String name, String nameTamil, String source, String citation, String taughtBy, String relation, String credit,
        String place, String district, String learnt, String occasion, String notes, String strokes,
        boolean photo, String photoCredit, Long addedBy, String addedByName, LocalDate added, String status, String reply) {

    boolean belongsTo(Visitor visitor) {
        return visitor.is(addedBy) || visitor.isKeeper();
    }

    boolean visibleTo(Visitor visitor) {
        return status.equals("shown") || belongsTo(visitor);
    }

    /**
     * The person who taught the kolam decides how they are named: by name, only as "grandmother", or not at all.
     * Everyone except the one who wrote the entry (and the keeper who checks it) sees no more than that.
     */
    Entry asSeenBy(Visitor visitor) {
        if (belongsTo(visitor)) return this;
        String shownName = credit.equals("name") ? taughtBy : null;
        String shownRelation = credit.equals("none") ? null : relation;
        return new Entry(id, kolamId, code, layout, style, dots, crossings, lines, name, nameTamil, source, citation,
                shownName, shownRelation, credit, place, district, learnt, occasion, notes, strokes, photo, photoCredit,
                null, addedByName, added, status, null);
    }
}
