package com.acko.claims.web;

import com.acko.claims.dto.AuditResponse;
import com.acko.claims.dto.ClaimDecisionResponse;
import com.acko.claims.dto.ClaimDetail;
import com.acko.claims.dto.ClaimRequest;
import com.acko.claims.dto.DocumentsRequest;
import com.acko.claims.dto.NoteRequest;
import com.acko.claims.dto.NoteResponse;
import com.acko.claims.service.ClaimService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** List claims (ops view). Optional filters: ?status=...&policy_no=... */
    @GetMapping("/claims")
    public List<ClaimDetail> list(@RequestParam(required = false) String status,
                                  @RequestParam(name = "policy_no", required = false) String policyNo) {
        return claimService.list(status, policyNo);
    }

    /**
     * Part C exact contract: file a claim and get the automated decision.
     * POST /api/claims →
     * {claim_id, status, flags, estimated_payable_inr, missing_documents, notifications}.
     */
    @PostMapping("/claims")
    public ClaimDecisionResponse decide(@RequestBody ClaimRequest request) {
        return claimService.fileAndDecide(request);
    }

    @GetMapping("/claims/{claimId}")
    public ClaimDetail get(@PathVariable String claimId) {
        return claimService.get(claimId);
    }

    @PostMapping("/claims/{claimId}/documents")
    public ClaimDetail addDocuments(@PathVariable String claimId,
                                    @RequestBody DocumentsRequest request) {
        return claimService.addDocuments(claimId, request.documents());
    }

    @PostMapping("/claims/{claimId}/notes")
    public NoteResponse addNote(@PathVariable String claimId, @RequestBody NoteRequest request) {
        return claimService.addNote(claimId, request);
    }

    @GetMapping("/claims/{claimId}/notes")
    public List<NoteResponse> notes(@PathVariable String claimId,
                                   @RequestParam(name = "visible_only", defaultValue = "false")
                                   boolean visibleOnly) {
        return claimService.notes(claimId, visibleOnly);
    }

    @GetMapping("/claims/{claimId}/audit")
    public List<AuditResponse> audit(@PathVariable String claimId) {
        return claimService.auditTrail(claimId);
    }
}
