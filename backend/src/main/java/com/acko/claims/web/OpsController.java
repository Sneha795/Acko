package com.acko.claims.web;

import com.acko.claims.domain.WorkflowRules;
import com.acko.claims.dto.ClaimDetail;
import com.acko.claims.dto.OpsActionRequest;
import com.acko.claims.dto.OpsSummaryResponse;
import com.acko.claims.repository.ClaimRepository;
import com.acko.claims.service.ClaimService;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class OpsController {

    private final ClaimService claimService;
    private final ClaimRepository claimRepository;

    public OpsController(ClaimService claimService, ClaimRepository claimRepository) {
        this.claimService = claimService;
        this.claimRepository = claimRepository;
    }

    /** Manual ops status transition (Level 1 workflow). */
    @PostMapping("/claims/{claimId}/actions")
    public ClaimDetail act(@PathVariable String claimId, @RequestBody OpsActionRequest request) {
        return claimService.act(claimId, request);
    }

    /** Counts per status, for the ops dashboard header. */
    @GetMapping("/ops/summary")
    public OpsSummaryResponse summary() {
        Map<String, Long> byStatus = new TreeMap<>();
        long total = 0;
        long open = 0;
        for (ClaimRepository.StatusCount sc : claimRepository.statusCounts()) {
            byStatus.put(sc.getStatus(), sc.getCnt());
            total += sc.getCnt();
            if (!WorkflowRules.TERMINAL.contains(sc.getStatus())) {
                open += sc.getCnt();
            }
        }
        return new OpsSummaryResponse(total, open, byStatus);
    }
}
