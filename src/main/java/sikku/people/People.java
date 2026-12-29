package sikku.people;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sikku.web.Refused;

/** Accounts and who is signed in. */
@Repository
public class People {

    static final Duration STAY_SIGNED_IN = Duration.ofDays(30);

    private static final SecureRandom RANDOM = new SecureRandom();
    // Compared against when the name does not exist, so that a wrong name takes as long as a wrong password.
    private static final String NOBODY = Passwords.hash("nobody");

    private final JdbcClient db;
    private final boolean forVisitors;

    People(JdbcClient db, @Value("${sikku.visitors}") boolean forVisitors) {
        this.db = db;
        this.forVisitors = forVisitors;
    }

    /**
     * The very first account belongs to whoever set the site up, so it becomes the keeper. A copy for visitors has no
     * keeper, because there the first could be anybody.
     */
    @Transactional
    public Person signUp(String name, String password) {
        name = name == null ? "" : name.strip().replaceAll("\\s+", " ");
        if (name.length() < 2 || name.length() > 40) throw Refused.badRequest("Choose a name between 2 and 40 letters long.");
        if (password == null || password.length() < 8) throw Refused.badRequest("Use at least 8 characters for the password.");
        if (password.length() > 200) throw Refused.badRequest("That password is too long.");
        boolean keeper = !forVisitors && db.sql("select count(*) from person").query(Integer.class).single() == 0;
        if (find(name).isPresent()) throw new Refused(HttpStatus.CONFLICT, "Someone already uses that name. Choose another.");
        try {
            db.sql("insert into person (name, password, keeper) values (?, ?, ?)")
                    .params(name, Passwords.hash(password), keeper).update();
        } catch (DuplicateKeyException e) {
            throw new Refused(HttpStatus.CONFLICT, "Someone already uses that name. Choose another.");
        }
        return find(name).orElseThrow().person();
    }

    public Person signIn(String name, String password) {
        Optional<Account> account = find(name == null ? "" : name.strip().replaceAll("\\s+", " "));
        boolean matches = Passwords.matches(password == null ? "" : password, account.map(Account::password).orElse(NOBODY));
        if (account.isEmpty() || !matches) {
            throw new Refused(HttpStatus.UNAUTHORIZED, "That name and password do not go together.");
        }
        return account.get().person();
    }

    private record Account(Person person, String password) {}

    private Optional<Account> find(String name) {
        return db.sql("select id, name, keeper, password from person where lower(name) = lower(?)").param(name)
                .query((row, i) -> new Account(
                        new Person(row.getLong("id"), row.getString("name"), row.getBoolean("keeper")),
                        row.getString("password")))
                .optional();
    }

    /** Starts a session and returns the secret that goes into the visitor's cookie. */
    public String remember(Person person) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime now = LocalDateTime.now();
        db.sql("delete from session where expires < ?").param(now).update();
        db.sql("insert into session (token, person_id, expires) values (?, ?, ?)")
                .params(sha256(token), person.id(), now.plus(STAY_SIGNED_IN)).update();
        return token;
    }

    public Optional<Person> remembered(String token) {
        return db.sql("""
                select person.id, name, keeper from session join person on person.id = person_id
                where token = ? and expires > ?""")
                .params(sha256(token), LocalDateTime.now())
                .query((row, i) -> new Person(row.getLong("id"), row.getString("name"), row.getBoolean("keeper")))
                .optional();
    }

    public void forget(String token) {
        db.sql("delete from session where token = ?").param(sha256(token)).update();
    }

    /** For the owner of the computer, who can start the site with --new-password=name. */
    @Transactional
    boolean replacePassword(String name, String password) {
        Optional<Account> account = find(name);
        if (account.isEmpty()) return false;
        long id = account.get().person().id();
        db.sql("update person set password = ? where id = ?").params(Passwords.hash(password), id).update();
        db.sql("delete from session where person_id = ?").param(id).update();
        return true;
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
