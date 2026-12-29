package sikku.people;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import sikku.web.Refused;

/** Slows down anyone trying passwords one after another: five wrong tries, then a wait of five minutes. */
@Component
class Attempts {

    private static final int ALLOWED = 5;
    private static final long WAIT = 5 * 60 * 1000;

    private record Tries(int count, long last) {}

    private final Map<String, Tries> failed = new ConcurrentHashMap<>();
    private final Clock clock = Clock.systemUTC();

    void check(String who) {
        Tries tries = failed.get(who);
        if (tries != null && tries.count >= ALLOWED && clock.millis() - tries.last < WAIT) {
            throw new Refused(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong passwords. Wait five minutes and try again.");
        }
    }

    void wrong(String who) {
        long now = clock.millis();
        if (failed.size() > 10_000) failed.values().removeIf(t -> now - t.last > WAIT);
        failed.merge(who, new Tries(1, now), (old, one) -> now - old.last > WAIT ? one : new Tries(old.count + 1, now));
    }

    void right(String who) {
        failed.remove(who);
    }
}
