package by.bsuir.roombooking.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    /** Системные часы. В тестах правил вместо них используется Clock.fixed(...). */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
