package com.acko.claims.web;

import com.acko.claims.dto.ResetResponse;
import com.acko.claims.service.SeedService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final SeedService seedService;

    public AdminController(SeedService seedService) {
        this.seedService = seedService;
    }

    /**
     * Part C contract: resets the database to exactly the seed data
     * (policies.json, garages.json, seed_claims.json).
     */
    @PostMapping("/reset")
    public ResetResponse reset(@RequestBody(required = false) Object body) {
        return seedService.reset();
    }
}
