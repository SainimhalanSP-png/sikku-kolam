package sikku.notebook;

/** What the notebook shows about an entry before you open it. */
public record Card(long id, String code, String name, String nameTamil, String place, String district, String source,
                   int dots, int lines, String status) {}
