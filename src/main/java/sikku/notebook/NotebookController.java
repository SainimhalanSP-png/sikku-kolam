package sikku.notebook;

import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import sikku.kolam.Kolam;
import sikku.people.Person;
import sikku.people.Visitor;
import sikku.photo.Pictures;
import sikku.web.Refused;

@RestController
@RequestMapping("/api")
class NotebookController {

    record Opened(Entry entry, boolean mine, List<Card> same, List<Notebook.Near> near) {}

    record Decision(boolean show, String reply) {}

    private final Notebook notebook;

    NotebookController(Notebook notebook) {
        this.notebook = notebook;
    }

    @GetMapping("/entries")
    Notebook.Page search(@RequestParam(required = false) String q, @RequestParam(required = false) String style,
                         @RequestParam(required = false) Integer size, @RequestParam(required = false) String lines,
                         @RequestParam(required = false) String symmetry, @RequestParam(required = false) String district,
                         @RequestParam(required = false) String occasion, @RequestParam(required = false) String source,
                         @RequestParam(defaultValue = "1") int page) {
        return notebook.search(new Notebook.Search(q, style, size, lines, symmetry, district, occasion, source, page));
    }

    @GetMapping("/entries/choices")
    Map<String, List<Notebook.Choice>> choices() {
        return Map.of("district", notebook.choices("district"), "occasion", notebook.choices("occasion"),
                "source", notebook.choices("source"));
    }

    @GetMapping("/entries/{id}")
    Opened open(@PathVariable long id, Visitor visitor) {
        Entry entry = entry(id, visitor);
        Kolam kolam = Kolam.read(entry.code());
        List<Card> same = notebook.sameKolam(kolam.key(), visitor).stream().filter(card -> card.id() != id).toList();
        return new Opened(entry.asSeenBy(visitor), entry.belongsTo(visitor), same, notebook.near(kolam, entry.kolamId()));
    }

    @PostMapping("/entries")
    Map<String, Object> add(@RequestBody Draft draft, Visitor visitor) {
        Person person = visitor.signedIn();
        String status = person.keeper() ? "shown" : "waiting";
        return Map.of("id", notebook.add(draft.checked(), person, status), "status", status);
    }

    @PutMapping("/entries/{id}")
    Map<String, Object> change(@PathVariable long id, @RequestBody Draft draft, Visitor visitor) {
        own(id, visitor);
        String status = visitor.isKeeper() ? "shown" : "waiting";
        notebook.change(id, draft.checked(), status);
        return Map.of("id", id, "status", status);
    }

    @DeleteMapping("/entries/{id}")
    void remove(@PathVariable long id, Visitor visitor) {
        own(id, visitor);
        notebook.remove(id);
    }

    @GetMapping("/entries/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable long id, Visitor visitor) {
        entry(id, visitor);
        byte[] jpeg = notebook.photo(id).orElseThrow(() -> Refused.notFound("There is no photo with this entry."));
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noCache()).body(jpeg);
    }

    @PutMapping("/entries/{id}/photo")
    void keepPhoto(@PathVariable long id, @RequestParam MultipartFile picture,
                   @RequestParam(required = false) String credit, Visitor visitor) throws java.io.IOException {
        own(id, visitor);
        String by = credit == null || credit.isBlank() ? null : credit.strip();
        if (by != null && by.length() > 200) throw Refused.badRequest("The photo credit can be at most 200 characters long.");
        notebook.keepPhoto(id, Pictures.clean(picture.getBytes()), by);
    }

    @DeleteMapping("/entries/{id}/photo")
    void removePhoto(@PathVariable long id, Visitor visitor) {
        own(id, visitor);
        notebook.removePhoto(id);
    }

    @GetMapping("/mine")
    List<Card> mine(Visitor visitor) {
        return notebook.addedBy(visitor.signedIn());
    }

    @GetMapping("/waiting")
    List<Card> waiting(Visitor visitor) {
        visitor.keeper();
        return notebook.waiting();
    }

    @PostMapping("/entries/{id}/decision")
    void decide(@PathVariable long id, @RequestBody Decision decision, Visitor visitor) {
        visitor.keeper();
        entry(id, visitor);
        String reply = decision.reply() == null || decision.reply().isBlank() ? null : decision.reply().strip();
        if (!decision.show() && reply == null) throw Refused.badRequest("Say what should be changed, so they know what to do.");
        if (reply != null && reply.length() > 300) throw Refused.badRequest("Keep the reply under 300 characters.");
        notebook.decide(id, decision.show(), reply);
    }

    /** The whole notebook as a table, so the records are never locked inside this site. */
    @GetMapping(value = "/notebook.csv", produces = "text/csv;charset=UTF-8")
    ResponseEntity<String> table() {
        List<Entry> entries = notebook.everythingShown().stream().map(e -> e.asSeenBy(new Visitor(null))).toList();
        return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=\"kolam-notebook.csv\"")
                .body(Table.of(entries));
    }

    private Entry entry(long id, Visitor visitor) {
        return notebook.find(id).filter(entry -> entry.visibleTo(visitor))
                .orElseThrow(() -> Refused.notFound("There is no kolam with that number in the notebook."));
    }

    private void own(long id, Visitor visitor) {
        visitor.signedIn();
        if (!entry(id, visitor).belongsTo(visitor)) {
            throw new Refused(HttpStatus.FORBIDDEN, "Only the person who added this kolam can change it.");
        }
    }
}
