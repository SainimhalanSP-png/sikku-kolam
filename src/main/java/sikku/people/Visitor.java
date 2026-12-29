package sikku.people;

import org.springframework.http.HttpStatus;
import sikku.web.Refused;

/** Whoever sent the request. person is null if they have not signed in. */
public record Visitor(Person person) {

    public Person signedIn() {
        if (person == null) throw new Refused(HttpStatus.UNAUTHORIZED, "Sign in first.");
        return person;
    }

    public Person keeper() {
        if (!signedIn().keeper()) throw new Refused(HttpStatus.FORBIDDEN, "Only a keeper of the notebook can do that.");
        return person;
    }

    public boolean is(Long id) { return person != null && id != null && person.id() == id; }

    public boolean isKeeper() { return person != null && person.keeper(); }
}
