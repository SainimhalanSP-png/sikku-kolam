package sikku.notebook;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class CopiesTest {

    @TempDir
    private Path folder;

    private JdbcClient database(String name) {
        return JdbcClient.create(new DriverManagerDataSource("jdbc:h2:file:" + folder.resolve(name).resolve("sikku"), "sikku", ""));
    }

    @Test
    void aCopyCanBeUnpackedAndRead() throws IOException {
        JdbcClient db = database("data");
        db.sql("CREATE TABLE said (words VARCHAR)").update();
        db.sql("INSERT INTO said VALUES ('புள்ளி முதலில்')").update();
        new Copies(db, folder.resolve("copies").toString()).copy();

        Path copy = folder.resolve("copies").resolve(LocalDate.now() + ".zip");
        Files.createDirectory(folder.resolve("again"));
        try (FileSystem zip = FileSystems.newFileSystem(copy)) {
            Files.copy(zip.getPath("sikku.mv.db"), folder.resolve("again/sikku.mv.db"));
        }
        assertEquals("புள்ளி முதலில்", database("again").sql("SELECT words FROM said").query(String.class).single());
    }

    @Test
    void onlySevenDaysAreKept() throws IOException {
        Path copies = Files.createDirectory(folder.resolve("copies"));
        for (int day = 1; day <= 9; day++) Files.createFile(copies.resolve("2026-01-0" + day + ".zip"));
        Files.createFile(copies.resolve("something else.txt"));
        Copies keeper = new Copies(database("data"), copies.toString());
        keeper.copy();
        keeper.copy();

        List<String> left = Copies.copiesIn(copies).stream().map(file -> file.getFileName().toString()).toList();
        assertEquals(7, left.size());
        assertEquals(LocalDate.now() + ".zip", left.getFirst());
        assertEquals("2026-01-04.zip", left.getLast());
        assertTrue(Files.exists(copies.resolve("something else.txt")));
    }
}
