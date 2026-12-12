package com.acko.claims.config;

import com.acko.claims.service.SeedService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Loads the official seed data (policies, garages, seed_claims.json) on first startup.
 * On later startups the persistent H2 database is left untouched;
 * POST /api/admin/reset restores the seed state at any time.
 */
@Component
public class SeedDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);

    private final SeedService seedService;

    public SeedDataLoader(SeedService seedService) {
        this.seedService = seedService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (seedService.databaseIsEmpty()) {
            log.info("Empty database detected - loading seed data...");
            seedService.reset();
        } else {
            log.info("Existing database found - seed load skipped (use POST /api/admin/reset to reload)");
        }
    }
}
