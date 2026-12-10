package com.mohamedbenzraidi.proconnect.common.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@RequiredArgsConstructor
@Component
@Profile("dev")
@ConditionalOnProperty(
        name = "app.seed.enabled",
        havingValue = "true"
)
public class DatabaseSeeder implements ApplicationRunner {

    private final SeedDataService seedDataService;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("Checking development seed data...");
        seedDataService.seed();
        log.info("Development seed data initialization completed.");
    }
}
