package sikku.board;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sikku.kolam.Comparison;
import sikku.kolam.Kolam;
import sikku.kolam.LineCount;
import sikku.kolam.OneLine;
import sikku.kolam.Shapes;
import sikku.kolam.Symmetry;
import sikku.notebook.Card;
import sikku.notebook.Notebook;
import sikku.people.Visitor;

/** Questions about a kolam that is being drawn. Nothing here is saved. */
@RestController
@RequestMapping("/api")
class BoardController {

    /** linesByMatrix is the same count found a second way, see LineCount. */
    record Facts(String code, String layout, String style, int dots, int crossings, int lines, int linesByMatrix,
                 String symmetry, int turns, List<Integer> mirrors, Map<String, Integer> shapes, List<Card> inNotebook) {}

    record Question(String code, boolean keepSymmetry) {}

    record Answer(String code, List<Integer> changed, boolean fewest, String symmetry, String note) {}

    record Difference(boolean sameDots, int gaps, List<Integer> different, String second, Facts firstFacts, Facts secondFacts) {}

    private static final long PATIENCE = 2500;

    private final Notebook notebook;

    BoardController(Notebook notebook) {
        this.notebook = notebook;
    }

    @GetMapping("/facts")
    Facts facts(@RequestParam String code, Visitor visitor) {
        return factsOf(Kolam.read(code), visitor);
    }

    private Facts factsOf(Kolam kolam, Visitor visitor) {
        Symmetry symmetry = Symmetry.of(kolam);
        return new Facts(kolam.code(), kolam.layout().name(), kolam.layout().style().name(), kolam.layout().dots().size(),
                kolam.crossings(), kolam.lines().size(), LineCount.byMatrix(kolam), symmetry.describe(), symmetry.turns(),
                symmetry.mirrors(), Shapes.count(kolam), notebook.sameKolam(kolam.key(), visitor));
    }

    /** The fewest changes that leave a single line. If asked, it also keeps as much of the symmetry as it can. */
    @PostMapping("/one-line")
    Answer oneLine(@RequestBody Question question) {
        Kolam kolam = Kolam.read(question.code());
        Symmetry whole = Symmetry.of(kolam);
        String note = null;
        if (question.keepSymmetry() && kolam.lineCount() > 1) {
            long stopAt = System.currentTimeMillis() + PATIENCE;
            for (Symmetry part : whole.parts()) {
                if (part.kept().size() == 1) break;
                Optional<String> why = OneLine.whyImpossible(kolam.layout(), part.kept(), OneLine.choices(kolam));
                if (why.isPresent()) {
                    if (note == null) note = why.get();
                    continue;
                }
                long left = stopAt - System.currentTimeMillis();
                if (left < 100) break;
                Optional<OneLine.Plan> plan = OneLine.keeping(part.kept(), kolam, Math.min(left, PATIENCE / 2));
                if (plan.isPresent()) return answer(plan.get(), note);
            }
        }
        return answer(OneLine.fewestChanges(kolam), note);
    }

    private static Answer answer(OneLine.Plan plan, String note) {
        return new Answer(plan.result().code(), plan.changes().stream().map(OneLine.Change::gap).toList(), plan.fewest(),
                Symmetry.of(plan.result()).describe(), note);
    }

    /** second comes back turned the way that matches the first most closely, so the two can be laid side by side. */
    @GetMapping("/compare")
    Difference compare(@RequestParam String a, @RequestParam String b, Visitor visitor) {
        Kolam first = Kolam.read(a), second = Kolam.read(b);
        Comparison comparison = Comparison.of(first, second);
        Kolam turned = comparison.sameDots() ? second.moved(comparison.move()) : second;
        return new Difference(comparison.sameDots(), comparison.gaps(), comparison.differentGaps(), turned.code(),
                factsOf(first, visitor), factsOf(turned, visitor));
    }
}
