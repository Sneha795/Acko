package com.acko.claims.web;

import com.acko.claims.dto.ResetResponse;
import com.acko.claims.dto.SlaRequest;
import com.acko.claims.dto.SlaRunResponse;
import com.acko.claims.service.ClaimService;
import com.acko.claims.service.SeedService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final SeedService seedService;
    private final ClaimService claimService;

    public AdminController(SeedService seedService, ClaimService claimService) {
        this.seedService = seedService;
        this.claimService = claimService;
    }

    /**
     * Part C contract: resets the database to exactly the seed data
     * (policies.json, garages.json, seed_claims.json).
     */
    @PostMapping("/reset")
    public ResetResponse reset(@RequestBody(required = false) Object body) {
        return seedService.reset();
    }

    /**
     * Part C contract: runs the SLA automation (S1/S2/S3) over all open
     * claims. Accepts an optional injected clock: {"now": "2026-12-12T18:00:00"}.
     */
    @PostMapping("/run-sla")
    public SlaRunResponse runSla(@RequestBody(required = false) SlaRequest request) {
        return claimService.runSla(request == null ? null : request.now());
    }
}
