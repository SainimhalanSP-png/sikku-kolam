package sikku.web;

import org.springframework.http.HttpStatus;

/** A request that is understood but not carried out. The message is shown to the person who made it. */
public class Refused extends RuntimeException {
    private final HttpStatus status;

    public Refused(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }

    public static Refused notFound(String message) { return new Refused(HttpStatus.NOT_FOUND, message); }
    public static Refused badRequest(String message) { return new Refused(HttpStatus.BAD_REQUEST, message); }
}
