package sikku.notebook;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Keeps a copy of the database for each of the last seven days the site was running. What somebody's grandmother
 * said about her kolam can't always be asked for twice. A copy is the database file in a zip: to go back to it, stop
 * the site and unpack it into the data folder.
 */
@Component
class Copies {

    private static final int KEPT = 7;
    private static final Logger log = LoggerFactory.getLogger(Copies.class);

    private final JdbcClient db;
    private final String folder;

    Copies(JdbcClient db, @Value("${sikku.copies}") String folder) {
        this.db = db;
        this.folder = folder;
    }

    /** Renews the copy of today every hour. */
    @Scheduled(initialDelay = 1, fixedRate = 60, timeUnit = TimeUnit.MINUTES)
    void copy() {
        if (folder.isBlank()) return;
        try {
            Path into = Files.createDirectories(Path.of(folder)), unfinished = into.resolve("unfinished");
            db.sql("BACKUP TO ?").param(unfinished.toString()).update();
            Files.move(unfinished, into.resolve(LocalDate.now() + ".zip"), StandardCopyOption.REPLACE_EXISTING);
            for (Path old : copiesIn(into).stream().skip(KEPT).toList()) Files.delete(old);
        } catch (IOException | DataAccessException e) {
            log.warn("Could not copy the database: {}", e.getMessage());
        }
    }

    /** Newest first. The names are dates, so they sort by themselves. */
    static List<Path> copiesIn(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".zip")).sorted(Comparator.reverseOrder()).toList();
        }
    }
}
