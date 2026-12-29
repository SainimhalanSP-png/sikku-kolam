package sikku.people;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sikku.web.Refused;

@RestController
@RequestMapping("/api/account")
class AccountController {

    record Credentials(String name, String password) {}

    private final People people;
    private final Attempts attempts;

    AccountController(People people, Attempts attempts) {
        this.people = people;
        this.attempts = attempts;
    }

    @GetMapping
    Map<String, Object> who(Visitor visitor) {
        return visitor.person() == null ? Map.of() : Map.of("person", visitor.person());
    }

    @PostMapping("/new")
    Person signUp(@RequestBody Credentials given, HttpServletRequest request, HttpServletResponse response) {
        Person person = people.signUp(given.name(), given.password());
        remember(person, request, response);
        return person;
    }

    @PostMapping("/sign-in")
    Person signIn(@RequestBody Credentials given, HttpServletRequest request, HttpServletResponse response) {
        String who = request.getRemoteAddr() + " " + String.valueOf(given.name()).strip().toLowerCase();
        attempts.check(who);
        Person person;
        try {
            person = people.signIn(given.name(), given.password());
        } catch (Refused e) {
            attempts.wrong(who);
            throw e;
        }
        attempts.right(who);
        remember(person, request, response);
        return person;
    }

    @PostMapping("/sign-out")
    void signOut(HttpServletRequest request, HttpServletResponse response) {
        String token = VisitorSetup.token(request);
        if (token != null) people.forget(token);
        setCookie("", Duration.ZERO, request, response);
    }

    private void remember(Person person, HttpServletRequest request, HttpServletResponse response) {
        setCookie(people.remember(person), People.STAY_SIGNED_IN, request, response);
    }

    /** The page's own scripts cannot read this cookie, and other sites cannot make the browser send it in a form. */
    private static void setCookie(String value, Duration age, HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(VisitorSetup.COOKIE, value)
                .httpOnly(true).sameSite("Lax").secure(request.isSecure()).path("/").maxAge(age).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
