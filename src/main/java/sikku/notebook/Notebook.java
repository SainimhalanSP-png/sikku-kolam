package sikku.notebook;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sikku.kolam.Comparison;
import sikku.kolam.Kolam;
import sikku.kolam.Symmetry;
import sikku.people.Person;
import sikku.people.Visitor;

/** Everything that reads or writes kolams in the database. */
@Repository
public class Notebook {

    static final int PAGE = 24;

    /** All fields are optional; null or blank means "any". */
    record Search(String words, String style, Integer size, String lines, String symmetry, String district, String occasion,
                  String source, int page) {}

    record Page(List<Card> cards, int total, int page, int pages) {}

    record Choice(String value, int count) {}

    record Near(Card card, int different) {}

    private static final String CARD = """
            select e.id, e.code, e.name, e.name_tamil, e.place, e.district, e.source, e.status, k.dots, k.lines
            from entry e join kolam k on k.id = e.kolam_id
            """;

    private static final RowMapper<Card> CARDS = (row, i) -> new Card(row.getLong("id"), row.getString("code"),
            row.getString("name"), row.getString("name_tamil"), row.getString("place"), row.getString("district"),
            row.getString("source"), row.getInt("dots"), row.getInt("lines"), row.getString("status"));

    private final JdbcClient db;

    Notebook(JdbcClient db) {
        this.db = db;
    }

    Page search(Search search) {
        StringBuilder where = new StringBuilder("where e.status = 'shown'");
        List<Object> values = new ArrayList<>();
        if (given(search.words)) {
            where.append("""
                     and (lower(e.name) like ? or e.name_tamil like ? or lower(e.place) like ? or lower(e.district) like ?
                     or lower(e.occasion) like ? or lower(e.notes) like ? or lower(e.citation) like ?)""");
            String like = "%" + search.words.strip().toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            for (int i = 0; i < 7; i++) values.add(like);
            int from = 0;
            while ((from = where.indexOf("like ?", from)) >= 0) {
                where.insert(from + 6, " escape '!'");
                from += 6;
            }
        }
        if (given(search.style)) add(where, values, "k.style = ?", search.style);
        if (search.size != null) add(where, values, "k.dots <= ?", search.size);
        if ("one".equals(search.lines)) where.append(" and k.lines = 1");
        if ("more".equals(search.lines)) where.append(" and k.lines > 1");
        if ("turn".equals(search.symmetry)) where.append(" and k.turns > 1");
        if ("mirror".equals(search.symmetry)) where.append(" and k.mirrors > 0");
        if ("none".equals(search.symmetry)) where.append(" and k.turns = 1 and k.mirrors = 0");
        if (given(search.district)) add(where, values, "e.district = ?", search.district);
        if (given(search.occasion)) add(where, values, "e.occasion = ?", search.occasion);
        if (given(search.source)) add(where, values, "e.source = ?", search.source);

        int total = db.sql("select count(*) from entry e join kolam k on k.id = e.kolam_id " + where)
                .params(values).query(Integer.class).single();
        int pages = Math.max(1, (total + PAGE - 1) / PAGE);
        int page = Math.clamp(search.page, 1, pages);
        // The newest comes first, so whatever people record stands before the starter pages.
        List<Card> cards = db.sql(CARD + where + " order by e.id desc limit " + PAGE + " offset " + (page - 1) * PAGE)
                .params(values).query(CARDS).list();
        return new Page(cards, total, page, pages);
    }

    private static boolean given(String text) {
        return text != null && !text.isBlank();
    }

    private static void add(StringBuilder where, List<Object> values, String condition, Object value) {
        where.append(" and ").append(condition);
        values.add(value);
    }

    /** Values that are actually in use, for the filters. column is one of ours, never something a visitor typed. */
    List<Choice> choices(String column) {
        return db.sql("select " + column + " as v, count(*) as n from entry where status = 'shown' and " + column
                        + " is not null group by " + column + " order by n desc, v limit 60")
                .query((row, i) -> new Choice(row.getString("v"), row.getInt("n"))).list();
    }

    Optional<Entry> find(long id) {
        return db.sql("""
                select e.*, k.layout, k.style, k.dots, k.crossings, k.lines, p.name as added_by_name,
                       photo.entry_id is not null as has_photo, photo.credit as photo_credit
                from entry e join kolam k on k.id = e.kolam_id
                left join person p on p.id = e.added_by
                left join photo on photo.entry_id = e.id
                where e.id = ?""").param(id).query(Notebook::entry).optional();
    }

    private static Entry entry(ResultSet r, int i) throws SQLException {
        return new Entry(r.getLong("id"), r.getLong("kolam_id"), r.getString("code"), r.getString("layout"),
                r.getString("style"), r.getInt("dots"), r.getInt("crossings"), r.getInt("lines"), r.getString("name"),
                r.getString("name_tamil"), r.getString("source"), r.getString("citation"), r.getString("taught_by"),
                r.getString("relation"), r.getString("credit"), r.getString("place"), r.getString("district"),
                r.getString("learnt"), r.getString("occasion"), r.getString("notes"), r.getString("strokes"),
                r.getBoolean("has_photo"), r.getString("photo_credit"), r.getObject("added_by", Long.class),
                r.getString("added_by_name"), r.getTimestamp("added").toLocalDateTime().toLocalDate(),
                r.getString("status"), r.getString("reply"));
    }

    /** Every entry of the same pattern, however it was turned and whatever it was called. */
    public List<Card> sameKolam(String key, Visitor visitor) {
        Long person = visitor.person() == null ? null : visitor.person().id();
        return db.sql(CARD + "where k.code = ? and (e.status = 'shown' or e.added_by = ?) order by e.id")
                .params(key, person).query(CARDS).list();
    }

    /** Kolams on the same dots that differ in only a few gaps, closest first. */
    List<Near> near(Kolam kolam, long kolamId) {
        record Other(long id, String code) {}
        List<Other> others = db.sql("select id, code from kolam where layout = ? and id <> ?")
                .params(kolam.layout().home().name(), kolamId)
                .query((row, i) -> new Other(row.getLong("id"), row.getString("code"))).list();
        List<Near> near = new ArrayList<>();
        int most = Math.max(2, kolam.layout().straightGaps() / 4);
        for (Other other : others) {
            int different = Comparison.of(kolam, Kolam.read(other.code)).differentGaps().size();
            if (different > most) continue;
            db.sql(CARD + "where k.id = ? and e.status = 'shown' order by e.id limit 1").param(other.id).query(CARDS).optional()
                    .ifPresent(card -> near.add(new Near(card, different)));
        }
        near.sort((a, b) -> a.different - b.different);
        return near.subList(0, Math.min(6, near.size()));
    }

    @Transactional
    public long add(Draft draft, Person by, String status) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        db.sql("""
                insert into entry (kolam_id, code, name, name_tamil, source, citation, taught_by, relation, credit, place,
                                   district, learnt, occasion, notes, strokes, added_by, status)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(fields(draft)).param(by == null ? null : by.id()).param(status)
                .update(key, "id");
        return key.getKeyAs(Long.class);
    }

    @Transactional
    void change(long id, Draft draft, String status) {
        db.sql("""
                update entry set kolam_id = ?, code = ?, name = ?, name_tamil = ?, source = ?, citation = ?, taught_by = ?,
                       relation = ?, credit = ?, place = ?, district = ?, learnt = ?, occasion = ?, notes = ?, strokes = ?,
                       status = ?, reply = null
                where id = ?""").params(fields(draft)).param(status).param(id).update();
        forgetUnusedKolams();
    }

    private List<Object> fields(Draft d) {
        List<Object> fields = new ArrayList<>();
        fields.add(kolamId(Kolam.read(d.code())));
        for (Object value : new Object[] {d.code(), d.name(), d.nameTamil(), d.source(), d.citation(), d.taughtBy(),
                d.relation(), d.credit(), d.place(), d.district(), d.learnt(), d.occasion(), d.notes(), d.strokes()}) {
            fields.add(value);
        }
        return fields;
    }

    private long kolamId(Kolam kolam) {
        String key = kolam.key();
        Optional<Long> known = db.sql("select id from kolam where code = ?").param(key).query(Long.class).optional();
        if (known.isPresent()) return known.get();
        Symmetry symmetry = Symmetry.of(kolam);
        GeneratedKeyHolder id = new GeneratedKeyHolder();
        db.sql("insert into kolam (code, layout, style, dots, crossings, lines, turns, mirrors) values (?, ?, ?, ?, ?, ?, ?, ?)")
                .params(key, kolam.layout().home().name(), kolam.layout().style().name(), kolam.layout().dots().size(),
                        kolam.crossings(), kolam.lines().size(), symmetry.turns(), symmetry.mirrors().size())
                .update(id, "id");
        return id.getKeyAs(Long.class);
    }

    @Transactional
    void remove(long id) {
        db.sql("delete from entry where id = ?").param(id).update();
        forgetUnusedKolams();
    }

    private void forgetUnusedKolams() {
        db.sql("delete from kolam where not exists (select 1 from entry where kolam_id = kolam.id)").update();
    }

    void decide(long id, boolean show, String reply) {
        db.sql("update entry set status = ?, reply = ? where id = ?").params(show ? "shown" : "returned", reply, id).update();
    }

    List<Card> waiting() {
        return db.sql(CARD + "where e.status = 'waiting' order by e.id").query(CARDS).list();
    }

    List<Card> addedBy(Person person) {
        return db.sql(CARD + "where e.added_by = ? order by e.id desc").param(person.id()).query(CARDS).list();
    }

    List<Entry> everythingShown() {
        return db.sql("select id from entry where status = 'shown' order by id").query(Long.class).list().stream()
                .map(id -> find(id).orElseThrow()).toList();
    }

    int size() {
        return db.sql("select count(*) from entry").query(Integer.class).single();
    }

    Optional<byte[]> photo(long id) {
        return db.sql("select jpeg from photo where entry_id = ?").param(id).query((row, i) -> row.getBytes("jpeg")).optional();
    }

    void keepPhoto(long id, byte[] jpeg, String credit) {
        db.sql("merge into photo (entry_id, jpeg, credit) key (entry_id) values (?, ?, ?)").params(id, jpeg, credit).update();
    }

    void removePhoto(long id) {
        db.sql("delete from photo where entry_id = ?").param(id).update();
    }
}
