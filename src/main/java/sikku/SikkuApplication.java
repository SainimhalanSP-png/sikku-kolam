package sikku;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SikkuApplication {
    public static void main(String[] args) {
        SpringApplication.run(SikkuApplication.class, args);
    }
}
