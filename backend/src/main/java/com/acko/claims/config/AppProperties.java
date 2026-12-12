package com.acko.claims.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application configuration (bound from application.yml).
 * app.cors.allowed-origins: frontends allowed to call the API.
 * app.seed.dir: folder holding policies.json, garages.json, seed_claims.json.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Cors cors, Seed seed) {

    public record Cors(List<String> allowedOrigins) {
    }

    public record Seed(String dir) {
    }
}
