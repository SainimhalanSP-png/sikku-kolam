package sikku.people;

import java.security.SecureRandom;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * There is no "forgot password" email, because sending email needs a paid service. Instead, whoever has the
 * computer the site runs on can start it once with --new-password=name and hand over the password it prints.
 */
@Component
class NewPassword implements ApplicationRunner {

    private final People people;

    NewPassword(People people) {
        this.people = people;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!arguments.containsOption("new-password")) return;
        for (String name : arguments.getOptionValues("new-password")) {
            String password = new SecureRandom().ints(12, 0, 32)
                    .mapToObj(i -> String.valueOf("abcdefghjkmnpqrstuvwxyz23456789".charAt(i % 31)))
                    .reduce("", String::concat);
            System.out.println(people.replacePassword(name, password)
                    ? "The new password for " + name + " is " + password
                    : "There is no account called " + name);
        }
    }
}
