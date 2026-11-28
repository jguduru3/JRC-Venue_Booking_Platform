package in.betteranalytics.venueops.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Business dates are evaluated in India Standard Time. Tests replace this bean with a fixed clock. */
@Configuration
public class AppClock {
    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @Bean
    public Clock clock() {
        return Clock.system(IST);
    }
}
