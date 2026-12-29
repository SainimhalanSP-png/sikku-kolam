package sikku.notebook;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fills a new notebook with the kolams in starters.txt, so the first visitor does not find it empty. Each line there
 * is: code | name | Tamil name | source | citation | place | district | notes, and for one of them a photograph and who
 * took it. None of them claims to have been told by a person.
 */
@Component
class StarterPages {

    private static final Logger log = LoggerFactory.getLogger(StarterPages.class);

    private final Notebook notebook;
    private final TransactionTemplate together;
    private final Resource starters;

    StarterPages(Notebook notebook, TransactionTemplate together, @Value("classpath:starters.txt") Resource starters) {
        this.notebook = notebook;
        this.together = together;
        this.starters = starters;
    }

    /** Before the site opens, and all of them or none, so that nobody ever finds the notebook half full. */
    @PostConstruct
    void fill() throws IOException {
        if (notebook.size() > 0) return;
        List<String> pages = starters.getContentAsString(StandardCharsets.UTF_8).lines()
                .filter(line -> !line.isBlank() && !line.startsWith("#")).toList();
        together.executeWithoutResult(status -> pages.forEach(this::add));
        log.info("New notebook: added {} starter pages", pages.size());
    }

    private void add(String line) {
        String[] f = line.split("\\|", -1);
        for (int i = 0; i < f.length; i++) f[i] = f[i].isBlank() ? null : f[i].strip();
        long id = notebook.add(new Draft(f[0], f[1], f[2], f[3], f[4], null, null, "none", f[5], f[6], null, null, f[7],
                null, false), null, "shown");
        if (f.length <= 8) return;
        try {
            notebook.keepPhoto(id, new ClassPathResource("static/img/" + f[8]).getContentAsByteArray(), f[9]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
