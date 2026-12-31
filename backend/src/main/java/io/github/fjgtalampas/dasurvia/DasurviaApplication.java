package io.github.fjgtalampas.dasurvia;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class DasurviaApplication {

    public static void main(String[] args) {
        SpringApplication.run(DasurviaApplication.class, args);
    }

    /** The app asks this for the time, so that tests can set it. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
